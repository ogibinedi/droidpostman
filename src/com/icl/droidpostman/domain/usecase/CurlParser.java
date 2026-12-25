package com.icl.droidpostman.domain.usecase;

import com.icl.droidpostman.domain.model.ApiRequest;
import com.icl.droidpostman.domain.model.AuthType;
import com.icl.droidpostman.domain.model.BodyType;
import com.icl.droidpostman.domain.model.KeyValue;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/** Turns a pasted cURL command into an editable request. Unknown flags are ignored. */
public final class CurlParser {
    private static final Set<String> WITH_VALUE = new HashSet<>(Arrays.asList(
            "-X", "--request", "-H", "--header", "-d", "--data", "--data-raw", "--data-binary",
            "--data-ascii", "--data-urlencode", "-F", "--form", "-u", "--user", "-A", "--user-agent",
            "-e", "--referer", "-b", "--cookie", "-o", "--output", "-m", "--max-time",
            "--connect-timeout", "--url", "--retry", "-x", "--proxy", "-w", "--write-out",
            "-T", "--upload-file", "--cacert", "--cert", "--key"));
    private static final String SHORT_WITH_VALUE = "XHduFAebomT";

    public ApiRequest parse(String command) {
        List<String> tokens = tokenize(command);
        if (tokens.isEmpty()) throw new IllegalArgumentException("Command is empty");

        ApiRequest r = new ApiRequest();
        String method = null;
        String url = null;
        String contentType = null;
        boolean head = false;
        boolean getMode = false;
        StringBuilder data = null;
        List<KeyValue> parts = new ArrayList<>();

        Iterator<String> it = tokens.iterator();
        String first = tokens.get(0);
        if (first.equals("curl")) it.next();
        while (it.hasNext()) {
            String a = it.next();
            if (!a.startsWith("-") || a.equals("-")) {
                if (url == null) url = a;
                continue;
            }
            String opt = a;
            String val = null;
            if (a.startsWith("--")) {
                int eq = a.indexOf('=');
                if (eq > 0) {
                    opt = a.substring(0, eq);
                    val = a.substring(eq + 1);
                }
            } else if (a.length() > 2 && SHORT_WITH_VALUE.indexOf(a.charAt(1)) >= 0) {
                opt = a.substring(0, 2);
                val = a.substring(2);
            } else if (a.length() > 2) {
                for (char c : a.substring(1).toCharArray()) {
                    if (c == 'I') head = true;
                    if (c == 'G') getMode = true;
                }
                continue;
            }
            if (WITH_VALUE.contains(opt) && val == null) val = it.hasNext() ? it.next() : "";

            switch (opt) {
                case "-X": case "--request": method = val.toUpperCase(); break;
                case "--url": url = val; break;
                case "-I": case "--head": head = true; break;
                case "-G": case "--get": getMode = true; break;
                case "-m": case "--max-time":
                    try {
                        r.timeoutSec = Math.max(1, (int) Math.ceil(Double.parseDouble(val)));
                    } catch (NumberFormatException ignored) {
                        // keep default
                    }
                    break;
                case "-d": case "--data": case "--data-raw": case "--data-binary": case "--data-ascii":
                    data = append(data, val);
                    break;
                case "--data-urlencode": {
                    int eq = val.indexOf('=');
                    String enc = eq >= 0 ? val.substring(0, eq + 1) + urlEncode(val.substring(eq + 1)) : urlEncode(val);
                    data = append(data, enc);
                    break;
                }
                case "-F": case "--form": {
                    int eq = val.indexOf('=');
                    if (eq > 0) parts.add(new KeyValue(val.substring(0, eq), val.substring(eq + 1), true));
                    break;
                }
                case "-u": case "--user": {
                    int c = val.indexOf(':');
                    r.authType = AuthType.BASIC;
                    r.authA = c >= 0 ? val.substring(0, c) : val;
                    r.authB = c >= 0 ? val.substring(c + 1) : "";
                    break;
                }
                case "-A": case "--user-agent": r.headers.add(new KeyValue("User-Agent", val, true)); break;
                case "-e": case "--referer": r.headers.add(new KeyValue("Referer", val, true)); break;
                case "-b": case "--cookie": r.headers.add(new KeyValue("Cookie", val, true)); break;
                case "-H": case "--header": {
                    int c = val.indexOf(':');
                    if (c <= 0) break;
                    String name = val.substring(0, c).trim();
                    String value = val.substring(c + 1).trim();
                    if (name.equalsIgnoreCase("Content-Type")) contentType = value;
                    if (!absorbAuth(r, name, value)) r.headers.add(new KeyValue(name, value, true));
                    break;
                }
                default:
                    break;
            }
        }
        if (url == null || url.trim().isEmpty()) throw new IllegalArgumentException("No URL found in command");
        url = url.trim();

        String body = data == null ? null : data.toString();
        if (getMode && body != null) {
            url += (url.contains("?") ? "&" : "?") + body;
            body = null;
        }
        r.url = url;
        r.method = head ? "HEAD" : method != null ? method : (body != null || !parts.isEmpty() ? "POST" : "GET");

        if (!parts.isEmpty()) {
            r.bodyType = BodyType.MULTIPART;
            r.form = parts;
        } else if (body != null) {
            applyBody(r, body, contentType);
        }
        dropRedundantContentType(r);
        return r;
    }

    private static void applyBody(ApiRequest r, String body, String contentType) {
        String ct = contentType == null ? "" : contentType.toLowerCase();
        String t = body.trim();
        if (ct.contains("json") || (ct.isEmpty() && (t.startsWith("{") || t.startsWith("[")))) {
            r.bodyType = BodyType.JSON;
            r.body = body;
        } else if (ct.contains("x-www-form-urlencoded") || (ct.isEmpty() && t.matches("[^\\s=&]+=[^\\s]*"))) {
            r.bodyType = BodyType.FORM;
            for (String pair : body.split("&")) {
                if (pair.isEmpty()) continue;
                int eq = pair.indexOf('=');
                String k = eq >= 0 ? pair.substring(0, eq) : pair;
                String v = eq >= 0 ? pair.substring(eq + 1) : "";
                r.form.add(new KeyValue(urlDecode(k), urlDecode(v), true));
            }
        } else {
            r.bodyType = BodyType.TEXT;
            r.body = body;
        }
    }

    /** The Content-Type header is implied by the body type, so keep it only when it adds information. */
    private static void dropRedundantContentType(ApiRequest r) {
        for (Iterator<KeyValue> i = r.headers.iterator(); i.hasNext(); ) {
            KeyValue h = i.next();
            if (!h.key.equalsIgnoreCase("Content-Type")) continue;
            String v = h.value.toLowerCase();
            boolean redundant = (r.bodyType == BodyType.JSON && v.contains("application/json"))
                    || (r.bodyType == BodyType.FORM && v.contains("x-www-form-urlencoded"))
                    || (r.bodyType == BodyType.TEXT && v.startsWith("text/plain"))
                    || r.bodyType == BodyType.MULTIPART;
            if (redundant) i.remove();
        }
    }

    private static boolean absorbAuth(ApiRequest r, String name, String value) {
        if (!name.equalsIgnoreCase("Authorization")) return false;
        if (value.regionMatches(true, 0, "Bearer ", 0, 7)) {
            r.authType = AuthType.BEARER;
            r.authA = value.substring(7).trim();
            return true;
        }
        if (value.regionMatches(true, 0, "Basic ", 0, 6)) {
            try {
                String raw = new String(Base64.getDecoder().decode(value.substring(6).trim()), StandardCharsets.UTF_8);
                int c = raw.indexOf(':');
                r.authType = AuthType.BASIC;
                r.authA = c >= 0 ? raw.substring(0, c) : raw;
                r.authB = c >= 0 ? raw.substring(c + 1) : "";
                return true;
            } catch (IllegalArgumentException e) {
                return false;
            }
        }
        return false;
    }

    private static StringBuilder append(StringBuilder sb, String v) {
        if (sb == null) return new StringBuilder(v);
        return sb.append('&').append(v);
    }

    private static String urlEncode(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String urlDecode(String s) {
        try {
            return URLDecoder.decode(s, "UTF-8");
        } catch (Exception e) {
            return s;
        }
    }

    /** Shell-style word splitting: single quotes, double quotes, $'ansi', backslash escapes, line continuations. */
    static List<String> tokenize(String input) {
        String s = input.trim().replace("\\\r\n", " ").replace("\\\n", " ");
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean started = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\'') {
                started = true;
                int end = s.indexOf('\'', i + 1);
                if (end < 0) end = s.length();
                cur.append(s, i + 1, end);
                i = end;
            } else if (c == '$' && i + 1 < s.length() && s.charAt(i + 1) == '\'') {
                started = true;
                i += 2;
                while (i < s.length() && s.charAt(i) != '\'') {
                    char d = s.charAt(i);
                    if (d == '\\' && i + 1 < s.length()) {
                        char e = s.charAt(++i);
                        cur.append(e == 'n' ? '\n' : e == 't' ? '\t' : e == 'r' ? '\r' : e);
                    } else {
                        cur.append(d);
                    }
                    i++;
                }
            } else if (c == '"') {
                started = true;
                i++;
                while (i < s.length() && s.charAt(i) != '"') {
                    char d = s.charAt(i);
                    if (d == '\\' && i + 1 < s.length() && "\"\\$`".indexOf(s.charAt(i + 1)) >= 0) {
                        cur.append(s.charAt(++i));
                    } else {
                        cur.append(d);
                    }
                    i++;
                }
            } else if (c == '\\' && i + 1 < s.length()) {
                started = true;
                cur.append(s.charAt(++i));
            } else if (Character.isWhitespace(c)) {
                if (started) {
                    out.add(cur.toString());
                    cur.setLength(0);
                    started = false;
                }
            } else {
                started = true;
                cur.append(c);
            }
        }
        if (started) out.add(cur.toString());
        return out;
    }
}
