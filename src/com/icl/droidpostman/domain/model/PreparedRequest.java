package com.icl.droidpostman.domain.model;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class PreparedRequest {
    public final String method;
    public final String url;
    public final List<KeyValue> headers;
    /** Lowercased header names that carry credentials and must not be forwarded across origins or downgraded to HTTP. */
    public final Set<String> sensitiveHeaders;
    /** Text body, or null. */
    public final String body;
    /** Multipart parts, or null when the body is not multipart. */
    public final List<KeyValue> multipart;
    public final int timeoutMs;
    public final boolean followRedirects;

    public PreparedRequest(String method, String url, List<KeyValue> headers, String body,
                           List<KeyValue> multipart, int timeoutMs, boolean followRedirects) {
        this(method, url, headers, body, multipart, timeoutMs, followRedirects, Collections.emptySet());
    }

    public PreparedRequest(String method, String url, List<KeyValue> headers, String body,
                           List<KeyValue> multipart, int timeoutMs, boolean followRedirects,
                           Set<String> sensitiveHeaders) {
        this.method = method;
        this.url = url;
        this.headers = headers;
        this.sensitiveHeaders = sensitiveHeaders == null
                ? Collections.emptySet()
                : Collections.unmodifiableSet(new HashSet<>(sensitiveHeaders));
        this.body = body;
        this.multipart = multipart;
        this.timeoutMs = timeoutMs;
        this.followRedirects = followRedirects;
    }
}
