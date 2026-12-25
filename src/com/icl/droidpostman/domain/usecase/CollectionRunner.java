package com.icl.droidpostman.domain.usecase;

import com.icl.droidpostman.domain.gateway.HttpGateway;
import com.icl.droidpostman.domain.model.ApiRequest;
import com.icl.droidpostman.domain.model.ApiResponse;
import com.icl.droidpostman.domain.model.Environment;
import com.icl.droidpostman.domain.model.PreparedRequest;
import com.icl.droidpostman.domain.model.RequestCollection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Runs every request in a collection sequentially and evaluates response assertions. */
public final class CollectionRunner {
    public static final class StepResult {
        public final String name;
        public final String method;
        public final String url;
        public final int code;
        public final long timeMs;
        public final String error;
        public final List<AssertionEvaluator.Result> assertions;
        public final boolean passed;

        StepResult(String name, String method, String url, int code, long timeMs,
                   String error, List<AssertionEvaluator.Result> assertions) {
            this.name = name;
            this.method = method;
            this.url = url;
            this.code = code;
            this.timeMs = timeMs;
            this.error = error;
            this.assertions = assertions;
            boolean ok = error == null;
            for (AssertionEvaluator.Result a : assertions) if (!a.passed) ok = false;
            this.passed = ok;
        }
    }

    public interface Listener {
        void onStep(int index, int total, StepResult result);
    }

    private final HttpGateway gateway;
    private final VariableResolver resolver = new VariableResolver();
    private final RequestAssembler assembler = new RequestAssembler();

    public CollectionRunner(HttpGateway gateway) {
        this.gateway = gateway;
    }

    public List<StepResult> run(RequestCollection col, Environment env,
                                HttpGateway.Cancellation cancellation, Listener listener) {
        List<StepResult> results = new ArrayList<>();
        List<ApiRequest> list = col.requests;
        int total = list.size();
        for (int i = 0; i < total; i++) {
            if (cancellation != null && cancellation.isCancelled()) break;
            ApiRequest req = list.get(i);
            ApiRequest resolved = resolver.resolve(req, env);
            ApiResponse res;
            if (resolved.url.trim().isEmpty()) {
                res = ApiResponse.failure("URL is empty", 0);
            } else {
                PreparedRequest prep = assembler.assemble(resolved);
                res = cancellation == null ? gateway.execute(prep) : gateway.execute(prep, cancellation);
            }
            if (cancellation != null && cancellation.isCancelled()) break;

            List<AssertionEvaluator.Result> checks;
            if (AssertionEvaluator.parseRules(req.assertions).isEmpty()) {
                if (res.isError()) {
                    checks = Collections.emptyList();
                } else {
                    boolean ok = res.code >= 200 && res.code < 400;
                    checks = Collections.singletonList(new AssertionEvaluator.Result(
                            "status < 400", ok, "status=" + res.code));
                }
            } else {
                checks = AssertionEvaluator.evaluate(res, req.assertions);
            }
            StepResult step = new StepResult(req.displayName(), resolved.method, resolved.url,
                    res.code, res.timeMs, res.error, checks);
            results.add(step);
            if (listener != null) listener.onStep(i, total, step);
        }
        return results;
    }
}
