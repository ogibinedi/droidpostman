package com.icl.droidpostman.domain.usecase;

import com.icl.droidpostman.domain.model.ApiRequest;
import com.icl.droidpostman.domain.model.KeyValue;
import com.icl.droidpostman.domain.model.PreparedRequest;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.regex.Pattern;

/** Turns an editable request into the final wire-level request. */
public final class RequestAssembler {
    private static final Pattern LOCAL = Pattern.compile(
            "^(localhost|127\\.|10\\.|192\\.168\\.|172\\.(1[6-9]|2\\d|3[01])\\.|0\\.0\\.0\\.0).*");

    public PreparedRequest assemble(ApiRequest r) {
        List<KeyValue> headers = new ArrayList<>();
        for (KeyValue kv : r.headers) {
            if (kv.isActive()) headers.add(new KeyValue(kv.key.trim(), kv.value, true));
        }
        addAuth(r, headers);

        String body = null;
        List<KeyValue> multipart = null;
        boolean allowsBody = !r.method.equals("GET") && !r.method.equals("HEAD");
        if (allowsBody) {
            switch (r.bodyType) {
                case JSON:
                case TEXT:
                    body = r.body;
                    break;
                case FORM:
                    body = encodeForm(r.form);
                    break;
                case MULTIPART:
                    multipart = new ArrayList<>();
                    for (KeyValue kv : r.form) if (kv.isActive()) multipart.add(kv);
                    // the transport adds the Content-Type header, because it carries the boundary
                    headers.removeIf(h -> h.key.equalsIgnoreCase("Content-Type"));
                    break;
                default:
                    break;
            }
            if (body != null && !hasHeader(headers, "Content-Type")) {
                headers.add(new KeyValue("Content-Type", r.bodyType.contentType, true));
            }
        }
        int timeoutMs = Math.max(1, r.timeoutSec) * 1000;
        return new PreparedRequest(r.method, buildUrl(r), headers, body, multipart, timeoutMs, r.followRedirects);
    }

    /** True when auth credentials would be sent over unencrypted HTTP to a non-local host. */
    public static boolean isInsecureAuth(ApiRequest r) {
        if (r.authType == com.icl.droidpostman.domain.model.AuthType.NONE) return false;
        String url = r.url == null ? "" : r.url.trim();
        if (url.isEmpty()) return false;
        String built = buildUrl(r);
        if (!built.regionMatches(true, 0, "http://", 0, 7)) return false;
        String rest = built.substring(7);
        int end = rest.length();
        for (int i = 0; i < rest.length(); i++) {
            char c = rest.charAt(i);
            if (c == '/' || c == '?' || c == '#') {
                end = i;
                break;
            }
        }
        String hostPort = rest.substring(0, end).toLowerCase();
        return !LOCAL.matcher(hostPort).matches();
    }

    private static String encodeForm(List<KeyValue> fields) {
        StringBuilder sb = new StringBuilder();
        for (KeyValue kv : fields) {
            if (!kv.isActive()) continue;
            if (sb.length() > 0) sb.append('&');
            sb.append(enc(kv.key.trim())).append('=').append(enc(kv.value));
        }
        return sb.toString();
    }

    static String buildUrl(ApiRequest r) {
        String url = r.url.trim();
        if (!url.matches("(?i)^[a-z][a-z0-9+.-]*://.*")) {
            url = (LOCAL.matcher(url).matches() ? "http://" : "https://") + url;
        }
        StringBuilder q = new StringBuilder();
        for (KeyValue kv : r.params) {
            if (!kv.isActive()) continue;
            if (q.length() > 0) q.append('&');
            q.append(enc(kv.key.trim())).append('=').append(enc(kv.value));
        }
        if (q.length() == 0) return url;
        String sep = !url.contains("?") ? "?" : (url.endsWith("?") || url.endsWith("&") ? "" : "&");
        return url + sep + q;
    }

    private static void addAuth(ApiRequest r, List<KeyValue> headers) {
        switch (r.authType) {
            case BEARER:
                if (!r.authA.isEmpty()) headers.add(new KeyValue("Authorization", "Bearer " + r.authA, true));
                break;
            case BASIC:
                String raw = r.authA + ":" + r.authB;
                String enc = Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
                headers.add(new KeyValue("Authorization", "Basic " + enc, true));
                break;
            case API_KEY:
                if (!r.authA.trim().isEmpty()) headers.add(new KeyValue(r.authA.trim(), r.authB, true));
                break;
            default:
                break;
        }
    }

    private static boolean hasHeader(List<KeyValue> headers, String name) {
        for (KeyValue kv : headers) if (kv.key.equalsIgnoreCase(name)) return true;
        return false;
    }

    private static String enc(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
