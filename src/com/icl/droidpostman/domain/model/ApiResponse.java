package com.icl.droidpostman.domain.model;

import java.util.ArrayList;
import java.util.List;

public final class ApiResponse {
    public int code;
    public String message = "";
    public long timeMs;
    public long size;
    public List<KeyValue> headers = new ArrayList<>();
    public String body = "";
    public String error;

    public boolean isError() {
        return error != null;
    }

    public static ApiResponse failure(String error, long timeMs) {
        ApiResponse r = new ApiResponse();
        r.error = error;
        r.timeMs = timeMs;
        return r;
    }
}
