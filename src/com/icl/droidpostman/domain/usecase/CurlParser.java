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
    public static final class ParseResult {
        public final ApiRequest request;
        public final List<String> warnings;

        ParseResult(ApiRequest request, List<String> warnings) {
            this.request = request;
            this.warnings = warnings;
        }
    }

    private static final Set<String> WITH_VALUE = new HashSet<>(Arrays.asList(
            "-X", "--request", "-H", "--header", "-d", "--data", "--data-raw", "--data-binary",
            "--data-ascii", "--data-urlencode", "--json", "-F", "--form", "-u", "--user",
            "-U", "--proxy-user", "-A", "--user-agent", "-e", "--referer", "-b", "--cookie",
            "-c", "--cookie-jar", "-o", "--output", "-D", "--dump-header", "-m", "--max-time",
            "--connect-timeout", "--url", "--retry", "--retry-delay", "--retry-max-time",
            "--max-redirs", "-x", "--proxy", "--proxy-header", "--proxy-cacert", "--proxy-cert",
            "--proxy-key", "-w", "--write-out", "-T", "--upload-file", "--cacert", "--capath",
            "--cert", "--cert-type", "--key", "--key-type", "--pass", "--ciphers", "--tls-max",
            "--proto", "--proto-redir", "--resolve", "--connect-to", "--interface", "--dns-servers",
            "--unix-socket", "--abstract-unix-socket", "--trace", "--trace-ascii", "--stderr",
            "-K", "--config", "--expect100-timeout", "--keepalive-time", "--limit-rate",
            "--speed-limit", "--speed-time", "-r", "--range", "-z", "--time-cond",
            "--etag-compare", "--etag-save", "--oauth2-bearer", "--aws-sigv4"));
    private static final String SHORT_WITH_VALUE = "XHduFAebomTUcDKrz";

    private static final class ParseState {
        final ApiRequest r = new ApiRequest();
        final List<KeyValue> parts = new ArrayList<>();
        final List<String> warnings = new ArrayList<>();
        String method;
        String url;
        String contentType;
        boolean head;
        boolean getMode;
        StringBuilder data;
    }

    public ApiRequest parse(String command) {
        return parseDetailed(command).request;
    }

    public ParseResult parseDetailed(String command) {
        List<String> tokens = tokenize(command);
        if (tokens.isEmpty()) throw new IllegalArgumentException("Command is empty");

        ParseState s = new ParseState();
        Iterator<String> it = tokens.iterator();
        String first = tokens.get(0);
        if (first.equals("curl")) it.next();
        while (it.hasNext()) {
            String a = it.next();
            if (!a.startsWith("-") || a.equals("-")) {
                if (s.url == null) s.url = a;
                continue;
            }
            if (a.equals("--")) {
                if (it.hasNext() && s.url == null) s.url = it.next();
                continue;
            }
            if (a.startsWith("--")) {
                String opt = a;
                String val = null;
                int eq = a.indexOf('=');
                if (eq > 0) {
                    opt = a.substring(0, eq);
                    val = a.substring(eq + 1);
                }
                if (WITH_VALUE.contains(opt) && val == null) val = it.hasNext() ? it.next() : "";
                applyOption(s, opt, val);
            } else {
                for (int i = 1; i < a.length(); i++) {
                    char c = a.charAt(i);
                    String opt = "-" + c;
                    if (SHORT_WITH_VALUE.indexOf(c) >= 0) {
                        String val = i + 1 < a.length() ? a.substring(i + 1) : (it.hasNext() ? it.next() : "");
                        applyOption(s, opt, val);
                        break;
                    }
                    applyOption(s, opt, null);
                }
            }
        }
        if (s.url == null || s.url.trim().isEmpty()) throw new IllegalArgumentException("No URL found in command");
        String url = s.url.trim();

        String body = s.data == null ? null : s.data.toString();
        if (s.getMode && body != null) {
            int hash = url.indexOf('#');
            String base = hash >= 0 ? url.substring(0, hash) : url;
            String fragment = hash >= 0 ? url.substring(hash) : "";
            url = base + (base.contains("?") ? "&" : "?") + body + fragment;
            body = null;
        }
        s.r.url = url;
        s.r.method = s.head ? "HEAD" : s.method != null ? s.method : (body != null || !s.parts.isEmpty() ? "POST" : "GET");

        if (!s.parts.isEmpty()) {
            s.r.bodyType = BodyType.MULTIPART;
            s.r.form = s.parts;
        } else if (body != null) {
            applyBody(s.r, body, s.contentType);
        }
        dropRedundantContentType(s.r);
        return new ParseResult(s.r, s.warnings);
    }

    private static void applyOption(ParseState s, String opt, String val) {
        String v = val == null ? "" : val;
        switch (opt) {
            case "-X": case "--request": s.method = v.toUpperCase(); break;
            case "--url": s.url = v; break;
            case "-I": case "--head": s.head = true; break;
            case "-G": case "--get": s.getMode = true; break;
            case "-m": case "--max-time":
                try {
                    s.r.timeoutSec = Math.max(1, (int) Math.ceil(Double.parseDouble(v)));
                } catch (NumberFormatException ignored) {
                    // keep default
                }
                break;
            case "--json":
                s.contentType = "application/json";
                s.data = append(s.data, v);
                if (v.startsWith("@") && v.length() > 1) {
                    s.warnings.add("JSON file \"" + v + "\" cannot be read automatically on Android; paste file contents into Body.");
                }
                break;
            case "-d": case "--data": case "--data-binary": case "--data-ascii":
                if (v.startsWith("@") && v.length() > 1 && !v.equals("@-")) {
                    s.warnings.add("Body file \"" + v + "\" cannot be read automatically on Android; paste file contents into Body.");
                }
                s.data = append(s.data, v);
                break;
            case "--data-raw":
                s.data = append(s.data, v);
                break;
            case "--data-urlencode": {
                int eq = v.indexOf('=');
                String enc = eq >= 0 ? v.substring(0, eq + 1) + urlEncode(v.substring(eq + 1)) : urlEncode(v);
                s.data = append(s.data, enc);
                break;
            }
            case "-F": case "--form": {
                int eq = v.indexOf('=');
                if (eq <= 0) break;
                String key = v.substring(0, eq);
                String rawVal = v.substring(eq + 1);
                if (rawVal.startsWith("@") && rawVal.length() > 1) {
                    String path = rawVal.substring(1);
                    int semi = path.indexOf(';');
                    String label = semi >= 0 ? path.substring(0, semi) : path;
                    s.parts.add(new KeyValue(key, label, false, null));
                    s.warnings.add("Multipart file \"" + key + "\" (" + rawVal + ") cannot be read automatically; attach it manually via File.");
                } else {
                    s.parts.add(new KeyValue(key, rawVal, true));
                }
                break;
            }
            case "-u": case "--user": {
                int c = v.indexOf(':');
                s.r.authType = AuthType.BASIC;
                s.r.authA = c >= 0 ? v.substring(0, c) : v;
                s.r.authB = c >= 0 ? v.substring(c + 1) : "";
                break;
            }
            case "--oauth2-bearer":
                s.r.authType = AuthType.BEARER;
                s.r.authA = v;
                break;
            case "-A": case "--user-agent": s.r.headers.add(new KeyValue("User-Agent", v, true)); break;
            case "-e": case "--referer": s.r.headers.add(new KeyValue("Referer", v, true)); break;
            case "-b": case "--cookie": s.r.headers.add(new KeyValue("Cookie", v, true, null, true)); break;
            case "-H": case "--header": {
                int c = v.indexOf(':');
                if (c <= 0) break;
                String name = v.substring(0, c).trim();
                String value = v.substring(c + 1).trim();
                if (name.equalsIgnoreCase("Content-Type")) s.contentType = value;
                if (!absorbAuth(s.r, name, value)) {
                    boolean secret = RequestAssembler.isSensitiveHeaderName(name);
                    s.r.headers.add(new KeyValue(name, value, true, null, secret));
                }
                break;
            }
            default:
                break;
        }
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
