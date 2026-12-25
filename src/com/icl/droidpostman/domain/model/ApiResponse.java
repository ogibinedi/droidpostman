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
    /** True when the response body exceeded the safety size limit and was truncated. */
    public boolean truncated;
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

    public String mimeType() {
        String ct = contentType();
        int semi = ct.indexOf(';');
        return (semi >= 0 ? ct.substring(0, semi) : ct).trim();
    }

    public boolean isImage() {
        String ct = contentType();
        return ct.startsWith("image/") && rawBytes != null && rawBytes.length > 0;
    }

    public boolean isBinary() {
        if (rawBytes == null || rawBytes.length == 0) return false;
        if (isImage()) return true;
        String mime = mimeType();
        if (mime.isEmpty()) return false;
        if (mime.startsWith("text/")
                || mime.endsWith("+json")
                || mime.endsWith("+xml")
                || mime.equals("application/json")
                || mime.equals("application/xml")
                || mime.equals("application/javascript")
                || mime.equals("application/x-javascript")
                || mime.equals("application/x-www-form-urlencoded")
                || mime.equals("application/graphql")) {
            return false;
        }
        return mime.startsWith("audio/")
                || mime.startsWith("video/")
                || mime.startsWith("font/")
                || mime.startsWith("application/");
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
