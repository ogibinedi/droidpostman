package com.icl.droidpostman.domain.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ApiResponse {
    public int code;
    public String message = "";
    public long timeMs;
    public long size;
    public List<KeyValue> headers = new ArrayList<>();
    public String body = "";
    /** Final resolved URL after redirects, used as base URL for HTML preview. */
    public String url = "";
    /** Raw response bytes, kept for binary previews (images) and lossless file saves. */
    public byte[] rawBytes;
    public String error;

    public boolean isError() {
        return error != null;
    }

    public String contentType() {
        for (KeyValue h : headers) {
            if (h.key != null && h.key.equalsIgnoreCase("Content-Type") && h.value != null) {
                return h.value.toLowerCase(Locale.US);
            }
        }
        return "";
    }

    public boolean isImage() {
        String ct = contentType();
        return ct.startsWith("image/") && rawBytes != null && rawBytes.length > 0;
    }

    public boolean isHtml() {
        if (contentType().contains("text/html")) return true;
        if (body == null) return false;
        String head = body.trim().toLowerCase(Locale.US);
        return head.startsWith("<!doctype html") || head.startsWith("<html");
    }

    public static ApiResponse failure(String error, long timeMs) {
        ApiResponse r = new ApiResponse();
        r.error = error;
        r.timeMs = timeMs;
        return r;
    }
}
