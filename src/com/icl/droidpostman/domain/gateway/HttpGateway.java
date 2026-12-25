package com.icl.droidpostman.domain.gateway;

import com.icl.droidpostman.domain.model.ApiResponse;
import com.icl.droidpostman.domain.model.PreparedRequest;

public interface HttpGateway {
    ApiResponse execute(PreparedRequest request);
}
