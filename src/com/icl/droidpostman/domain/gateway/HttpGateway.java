package com.icl.droidpostman.domain.gateway;

import com.icl.droidpostman.domain.model.ApiResponse;
import com.icl.droidpostman.domain.model.PreparedRequest;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public interface HttpGateway {
    final class Cancellation {
        private final AtomicBoolean cancelled = new AtomicBoolean(false);
        private final AtomicReference<Runnable> hook = new AtomicReference<>();

        public boolean isCancelled() {
            return cancelled.get();
        }

        public void setOnCancel(Runnable action) {
            hook.set(action);
            if (cancelled.get() && action != null) action.run();
        }

        public void cancel() {
            if (cancelled.compareAndSet(false, true)) {
                Runnable action = hook.getAndSet(null);
                if (action != null) action.run();
            }
        }
    }

    ApiResponse execute(PreparedRequest request);

    default ApiResponse execute(PreparedRequest request, Cancellation cancellation) {
        return execute(request);
    }
}
