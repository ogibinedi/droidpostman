package com.icl.droidpostman.domain.usecase;

import com.icl.droidpostman.domain.model.ApiRequest;
import com.icl.droidpostman.domain.repository.EnvironmentRepository;

/** Builds a cURL command for a request, with environment variables already substituted. */
public final class ExportCurlUseCase {
    private final EnvironmentRepository environments;
    private final VariableResolver resolver = new VariableResolver();
    private final RequestAssembler assembler = new RequestAssembler();
    private final CurlBuilder builder = new CurlBuilder();

    public ExportCurlUseCase(EnvironmentRepository environments) {
        this.environments = environments;
    }

    public String execute(ApiRequest request) {
        return builder.build(assembler.assemble(resolver.resolve(request, environments.active())));
    }
}
