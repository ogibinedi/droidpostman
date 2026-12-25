package com.icl.droidpostman.domain.model;

import java.util.List;

public final class PreparedRequest {
    public final String method;
    public final String url;
    public final List<KeyValue> headers;
    /** Text body, or null. */
    public final String body;
    /** Multipart parts, or null when the body is not multipart. */
    public final List<KeyValue> multipart;
    public final int timeoutMs;
    public final boolean followRedirects;

    public PreparedRequest(String method, String url, List<KeyValue> headers, String body,
                           List<KeyValue> multipart, int timeoutMs, boolean followRedirects) {
        this.method = method;
        this.url = url;
        this.headers = headers;
        this.body = body;
        this.multipart = multipart;
        this.timeoutMs = timeoutMs;
        this.followRedirects = followRedirects;
    }
}
