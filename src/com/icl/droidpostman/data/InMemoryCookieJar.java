package com.icl.droidpostman.data;

import com.icl.droidpostman.domain.gateway.CookieJar;
import java.net.URI;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/** Thread-safe in-memory CookieJar supporting domain, path, Secure, Max-Age, and Expires. */
public final class InMemoryCookieJar implements CookieJar {
    public static final class Entry {
        public final String name;
        public final String value;
        public final String domain;
        public final boolean hostOnly;
        public final String path;
        public final boolean secure;
        public final long expiresAtMs; // 0 = session

        public Entry(String name, String value, String domain, boolean hostOnly,
                     String path, boolean secure, long expiresAtMs) {
            this.name = name;
            this.value = value;
            this.domain = domain;
            this.hostOnly = hostOnly;
            this.path = path;
            this.secure = secure;
            this.expiresAtMs = expiresAtMs;
        }

        boolean isExpired(long now) {
            return expiresAtMs > 0 && now >= expiresAtMs;
        }

        boolean matches(String scheme, String host, String reqPath) {
            if (secure && !"https".equalsIgnoreCase(scheme)) return false;
            boolean domainMatch = hostOnly
                    ? host.equals(domain)
                    : host.equals(domain) || host.endsWith("." + domain);
            if (!domainMatch) return false;
            if (path.equals("/")) return true;
            return reqPath.equals(path) || reqPath.startsWith(path.endsWith("/") ? path : path + "/");
        }
    }

    private final List<Entry> cookies = new ArrayList<>();

    @Override public synchronized String headerFor(String url) {
        URI uri = parseUri(url);
        if (uri == null || uri.getHost() == null) return null;
        prune();
        String scheme = uri.getScheme() == null ? "http" : uri.getScheme();
        String host = uri.getHost().toLowerCase(Locale.US);
        String path = normalizePath(uri.getRawPath());
        StringBuilder sb = new StringBuilder();
        for (Entry e : cookies) {
            if (!e.matches(scheme, host, path)) continue;
            if (sb.length() > 0) sb.append("; ");
            sb.append(e.name).append('=').append(e.value);
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    @Override public synchronized void saveFrom(String url, List<String> setCookieHeaders) {
        if (setCookieHeaders == null || setCookieHeaders.isEmpty()) return;
        URI uri = parseUri(url);
        if (uri == null || uri.getHost() == null) return;
        String host = uri.getHost().toLowerCase(Locale.US);
        String defaultPath = defaultPath(uri.getRawPath());
        long now = System.currentTimeMillis();

        for (String header : setCookieHeaders) {
            if (header == null || header.trim().isEmpty()) continue;
            Entry parsed = parseCookie(header, host, defaultPath, now);
            if (parsed == null) continue;
            removeMatching(parsed.name, parsed.domain, parsed.path);
            if (!parsed.isExpired(now)) cookies.add(parsed);
        }
    }

    @Override public synchronized int count() {
        prune();
        return cookies.size();
    }

    @Override public synchronized List<String> summary() {
        prune();
        List<String> out = new ArrayList<>();
        for (Entry e : cookies) {
            out.add(e.name + "=" + e.value + "  (" + e.domain + e.path + (e.secure ? ", Secure" : "") + ")");
        }
        return out;
    }

    @Override public synchronized void clear() {
        cookies.clear();
    }

    public synchronized List<Entry> snapshot() {
        prune();
        return new ArrayList<>(cookies);
    }

    public synchronized void restore(List<Entry> entries) {
        cookies.clear();
        if (entries == null) return;
        long now = System.currentTimeMillis();
        for (Entry e : entries) {
            if (e != null && e.name != null && !e.name.isEmpty() && !e.isExpired(now)) {
                cookies.add(e);
            }
        }
    }

    private void removeMatching(String name, String domain, String path) {
        for (Iterator<Entry> it = cookies.iterator(); it.hasNext(); ) {
            Entry e = it.next();
            if (e.name.equals(name) && e.domain.equals(domain) && e.path.equals(path)) it.remove();
        }
    }

    private void prune() {
        long now = System.currentTimeMillis();
        for (Iterator<Entry> it = cookies.iterator(); it.hasNext(); ) {
            if (it.next().isExpired(now)) it.remove();
        }
    }

    private static Entry parseCookie(String header, String host, String defaultPath, long now) {
        String[] parts = header.split(";");
        int eq = parts[0].indexOf('=');
        if (eq <= 0) return null;
        String name = parts[0].substring(0, eq).trim();
        String value = parts[0].substring(eq + 1).trim();
        if (name.isEmpty()) return null;

        String domain = host;
        boolean hostOnly = true;
        String path = defaultPath;
        boolean secure = false;
        long expiresAt = 0;

        boolean hasMaxAge = false;
        for (int i = 1; i < parts.length; i++) {
            String attr = parts[i].trim();
            int aEq = attr.indexOf('=');
            String k = (aEq >= 0 ? attr.substring(0, aEq) : attr).trim().toLowerCase(Locale.US);
            String v = aEq >= 0 ? attr.substring(aEq + 1).trim() : "";
            switch (k) {
                case "domain":
                    if (!v.isEmpty()) {
                        String d = v.toLowerCase(Locale.US);
                        if (d.startsWith(".")) d = d.substring(1);
                        if (host.equals(d) || host.endsWith("." + d)) {
                            domain = d;
                            hostOnly = false;
                        }
                    }
                    break;
                case "path":
                    if (v.startsWith("/")) path = v;
                    break;
                case "secure":
                    secure = true;
                    break;
                case "max-age":
                    try {
                        long sec = Long.parseLong(v);
                        expiresAt = sec <= 0 ? 1 : now + (sec * 1000L);
                        hasMaxAge = true;
                    } catch (NumberFormatException ignored) {
                        // ignore invalid max-age
                    }
                    break;
                case "expires":
                    if (!hasMaxAge) {
                        try {
                            long ms = ZonedDateTime.parse(v, DateTimeFormatter.RFC_1123_DATE_TIME)
                                    .toInstant().toEpochMilli();
                            expiresAt = ms <= now ? 1 : ms;
                        } catch (Exception ignored) {
                            // ignore unparseable expires date
                        }
                    }
                    break;
                default:
                    break;
            }
        }
        return new Entry(name, value, domain, hostOnly, path, secure, expiresAt);
    }

    private static URI parseUri(String url) {
        try {
            return URI.create(url);
        } catch (Exception e) {
            return null;
        }
    }

    private static String normalizePath(String path) {
        return path == null || path.isEmpty() ? "/" : path;
    }

    private static String defaultPath(String path) {
        if (path == null || !path.startsWith("/")) return "/";
        int last = path.lastIndexOf('/');
        return last <= 0 ? "/" : path.substring(0, last);
    }
}
