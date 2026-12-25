package com.icl.droidpostman.domain.usecase;

import com.icl.droidpostman.domain.gateway.HttpGateway;
import com.icl.droidpostman.domain.model.ApiRequest;
import com.icl.droidpostman.domain.model.ApiResponse;
import com.icl.droidpostman.domain.model.PreparedRequest;
import com.icl.droidpostman.domain.repository.EnvironmentRepository;
import com.icl.droidpostman.domain.repository.HistoryRepository;

public final class SendRequestUseCase {
    private final HttpGateway gateway;
    private final HistoryRepository history;
    private final EnvironmentRepository environments;
    private final VariableResolver resolver = new VariableResolver();
    private final RequestAssembler assembler = new RequestAssembler();

    public SendRequestUseCase(HttpGateway gateway, HistoryRepository history, EnvironmentRepository environments) {
        this.gateway = gateway;
        this.history = history;
        this.environments = environments;
    }

    public ApiResponse execute(ApiRequest request) {
        return execute(request, null);
    }

    public ApiResponse execute(ApiRequest request, HttpGateway.Cancellation cancellation) {
        history.add(request);
        ApiRequest resolved = resolver.resolve(request, environments.active());
        if (resolved.url.trim().isEmpty()) return ApiResponse.failure("URL is empty", 0);
        PreparedRequest prepared = assembler.assemble(resolved);
        return cancellation == null ? gateway.execute(prepared) : gateway.execute(prepared, cancellation);
    }
}
