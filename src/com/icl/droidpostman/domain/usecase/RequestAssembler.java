package com.icl.droidpostman.domain.usecase;

import com.icl.droidpostman.domain.model.ApiRequest;
import com.icl.droidpostman.domain.model.AuthType;
import com.icl.droidpostman.domain.model.KeyValue;
import com.icl.droidpostman.domain.model.PreparedRequest;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Turns an editable request into the final wire-level request. */
public final class RequestAssembler {
    public PreparedRequest assemble(ApiRequest r) {
        List<KeyValue> headers = new ArrayList<>();
        Set<String> sensitive = new HashSet<>();
        for (KeyValue kv : r.headers) {
            if (!kv.isActive()) continue;
            String name = kv.key.trim();
            headers.add(new KeyValue(name, kv.value, true, null, kv.secret));
            if (kv.secret || isSensitiveHeaderName(name)) sensitive.add(name.toLowerCase(Locale.US));
        }
        addAuth(r, headers, sensitive);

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
        return new PreparedRequest(r.method, buildUrl(r), headers, body, multipart, timeoutMs, r.followRedirects, sensitive);
    }

    public static boolean isSensitiveHeaderName(String name) {
        if (name == null) return false;
        String lower = name.trim().toLowerCase(Locale.US);
        return lower.equals("authorization")
                || lower.equals("proxy-authorization")
                || lower.equals("cookie")
                || lower.equals("x-api-key")
                || lower.equals("api-key")
                || lower.equals("apikey")
                || lower.equals("x-auth-token");
    }

    /** Query, form, JSON and variable names whose values count as secrets when exporting. */
    private static final String SECRET_FIELDS =
            "password|passwd|pwd|passcode|otp|pin|secret|client[_-]?secret|token|access[_-]?token"
            + "|refresh[_-]?token|id[_-]?token|auth[_-]?token|api[_-]?key|x[_-]?api[_-]?key|x[_-]?auth[_-]?token";

    public static boolean isSensitiveFieldName(String name) {
        return name != null && name.trim().toLowerCase(Locale.US).matches(SECRET_FIELDS);
    }

    /** Blanks secret values (strings and JSON numbers) inside a JSON body or a URL query string. */
    public static String maskSecrets(String text) {
        if (text == null) return null;
        return text
                .replaceAll("(?i)(\"(?:" + SECRET_FIELDS + ")\"\\s*:\\s*\")(?:[^\"\\\\]++|\\\\.)*+(\")", "$1$2")
                .replaceAll("(?i)(\"(?:" + SECRET_FIELDS + ")\"\\s*:\\s*)-?\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?\\b", "$1null")
                .replaceAll("(?i)((?:^|[?&])(?:" + SECRET_FIELDS + ")=)[^&#\\s]*", "$1");
    }

    /** True when auth credentials would be sent over unencrypted HTTP to a non-local host. */
    public static boolean isInsecureAuth(ApiRequest r) {
        boolean hasAuth = r.authType != AuthType.NONE;
        if (!hasAuth) {
            for (KeyValue h : r.headers) {
                if (h.isActive()) {
                    String lower = h.key.trim().toLowerCase(Locale.US);
                    if (lower.equals("authorization") || lower.equals("proxy-authorization")) {
                        hasAuth = true;
                        break;
                    }
                }
            }
        }
        if (!hasAuth) return false;
        String url = r.url == null ? "" : r.url.trim();
        if (url.isEmpty()) return false;
        String built = buildUrl(r);
        if (!built.regionMatches(true, 0, "http://", 0, 7)) return false;
        return !isLocalHost(extractHost(built));
    }

    static boolean isLocalHost(String hostPort) {
        String host = stripPortAndBrackets(hostPort).toLowerCase(Locale.US);
        if (host.isEmpty()) return false;
        if (host.equals("localhost") || host.equals("0.0.0.0") || host.equals("::1")) return true;
        int[] octets = parseIpv4(host);
        if (octets == null) return false;
        return octets[0] == 127
                || octets[0] == 10
                || (octets[0] == 192 && octets[1] == 168)
                || (octets[0] == 172 && octets[1] >= 16 && octets[1] <= 31);
    }

    private static String extractHost(String url) {
        int schemeEnd = url.indexOf("://");
        String rest = schemeEnd >= 0 ? url.substring(schemeEnd + 3) : url;
        int end = rest.length();
        for (int i = 0; i < rest.length(); i++) {
            char c = rest.charAt(i);
            if (c == '/' || c == '?' || c == '#') {
                end = i;
                break;
            }
        }
        String authority = rest.substring(0, end);
        int at = authority.lastIndexOf('@');
        return at >= 0 ? authority.substring(at + 1) : authority;
    }

    private static String stripPortAndBrackets(String hostPort) {
        if (hostPort == null) return "";
        String s = hostPort.trim();
        if (s.startsWith("[")) {
            int close = s.indexOf(']');
            return close > 0 ? s.substring(1, close) : s;
        }
        int colon = s.indexOf(':');
        if (colon >= 0 && s.indexOf(':', colon + 1) < 0) {
            return s.substring(0, colon);
        }
        return s;
    }

    private static int[] parseIpv4(String host) {
        String[] parts = host.split("\\.", -1);
        if (parts.length != 4) return null;
        int[] out = new int[4];
        for (int i = 0; i < 4; i++) {
            if (parts[i].isEmpty() || parts[i].length() > 3) return null;
            int val = 0;
            for (int j = 0; j < parts[i].length(); j++) {
                char c = parts[i].charAt(j);
                if (c < '0' || c > '9') return null;
                val = val * 10 + (c - '0');
            }
            if (val > 255) return null;
            out[i] = val;
        }
        return out;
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
            url = (isLocalHost(extractHost(url)) ? "http://" : "https://") + url;
        }
        StringBuilder q = new StringBuilder();
        for (KeyValue kv : r.params) {
            if (!kv.isActive()) continue;
            if (q.length() > 0) q.append('&');
            q.append(enc(kv.key.trim())).append('=').append(enc(kv.value));
        }
        if (q.length() == 0) return url;
        int hash = url.indexOf('#');
        String base = hash >= 0 ? url.substring(0, hash) : url;
        String fragment = hash >= 0 ? url.substring(hash) : "";
        String sep = !base.contains("?") ? "?" : (base.endsWith("?") || base.endsWith("&") ? "" : "&");
        return base + sep + q + fragment;
    }

    private static void addAuth(ApiRequest r, List<KeyValue> headers, Set<String> sensitive) {
        switch (r.authType) {
            case BEARER:
                if (!r.authA.isEmpty()) {
                    headers.add(new KeyValue("Authorization", "Bearer " + r.authA, true));
                    sensitive.add("authorization");
                }
                break;
            case BASIC: {
                String raw = r.authA + ":" + r.authB;
                String enc = Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
                headers.add(new KeyValue("Authorization", "Basic " + enc, true));
                sensitive.add("authorization");
                break;
            }
            case API_KEY:
                if (!r.authA.trim().isEmpty()) {
                    String name = r.authA.trim();
                    headers.add(new KeyValue(name, r.authB, true));
                    sensitive.add(name.toLowerCase(Locale.US));
                }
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
