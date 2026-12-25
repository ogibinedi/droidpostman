package com.icl.droidpostman.data;

import com.icl.droidpostman.domain.gateway.CookieJar;
import com.icl.droidpostman.domain.gateway.FileSource;
import com.icl.droidpostman.domain.gateway.HttpGateway;
import com.icl.droidpostman.domain.model.ApiResponse;
import com.icl.droidpostman.domain.model.KeyValue;
import com.icl.droidpostman.domain.model.PreparedRequest;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class HttpUrlConnectionGateway implements HttpGateway {
    private static final int MAX_BYTES = 5 * 1024 * 1024;
    private static final int MAX_REDIRECTS = 10;
    private final FileSource files;
    private final CookieJar cookies;

    public HttpUrlConnectionGateway(FileSource files, CookieJar cookies) {
        this.files = files;
        this.cookies = cookies;
    }

    @Override public ApiResponse execute(PreparedRequest req) {
        return execute(req, null);
    }

    @Override public ApiResponse execute(PreparedRequest req, Cancellation cancellation) {
        long start = System.currentTimeMillis();
        String currentUrl = req.url;
        String method = req.method;
        boolean sendBody = true;
        List<KeyValue> currentHeaders = new ArrayList<>(req.headers);

        for (int hops = 0; hops <= MAX_REDIRECTS; hops++) {
            if (isCancelled(cancellation)) {
                return ApiResponse.failure("Request cancelled", System.currentTimeMillis() - start);
            }
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(currentUrl).openConnection();
                final HttpURLConnection activeConn = conn;
                if (cancellation != null) {
                    cancellation.setOnCancel(activeConn::disconnect);
                }
                conn.setConnectTimeout(req.timeoutMs);
                conn.setReadTimeout(req.timeoutMs);
                conn.setInstanceFollowRedirects(false);
                conn.setRequestMethod(method);
                boolean hasCookieHeader = false;
                for (KeyValue h : currentHeaders) {
                    if (h.key.equalsIgnoreCase("Cookie")) hasCookieHeader = true;
                    conn.setRequestProperty(h.key, h.value);
                }
                if (!hasCookieHeader && cookies != null) {
                    String cookieHeader = cookies.headerFor(currentUrl);
                    if (cookieHeader != null) conn.setRequestProperty("Cookie", cookieHeader);
                }

                if (sendBody && req.multipart != null) {
                    writeMultipart(conn, req.multipart);
                } else if (sendBody && req.body != null) {
                    conn.setDoOutput(true);
                    byte[] data = req.body.getBytes(StandardCharsets.UTF_8);
                    conn.setFixedLengthStreamingMode(data.length);
                    try (OutputStream os = conn.getOutputStream()) {
                        os.write(data);
                    }
                }

                if (isCancelled(cancellation)) {
                    return ApiResponse.failure("Request cancelled", System.currentTimeMillis() - start);
                }

                int code = conn.getResponseCode();
                Map<String, List<String>> respHeaders = conn.getHeaderFields();
                if (cookies != null) {
                    for (Map.Entry<String, List<String>> e : respHeaders.entrySet()) {
                        if (e.getKey() != null && e.getKey().equalsIgnoreCase("Set-Cookie")) {
                            cookies.saveFrom(currentUrl, e.getValue());
                        }
                    }
                }
                String location = conn.getHeaderField("Location");
                if (req.followRedirects && isRedirect(code) && location != null && !location.isEmpty()) {
                    if (hops == MAX_REDIRECTS) {
                        return ApiResponse.failure("Too many redirects (>" + MAX_REDIRECTS + ")",
                                System.currentTimeMillis() - start);
                    }
                    URL prev = new URL(currentUrl);
                    URL next = new URL(prev, location);
                    if (!sameOrigin(prev, next) || isSchemeDowngrade(prev, next)) {
                        stripSensitiveHeaders(currentHeaders, req.sensitiveHeaders);
                    }
                    currentUrl = next.toString();
                    if (code == 303 || ((code == 301 || code == 302) && method.equals("POST"))) {
                        method = "GET";
                        sendBody = false;
                        stripBodyHeaders(currentHeaders);
                    }
                    conn.disconnect();
                    continue;
                }

                ApiResponse res = new ApiResponse();
                res.code = code;
                res.message = conn.getResponseMessage() == null ? "" : conn.getResponseMessage();
                for (Map.Entry<String, List<String>> e : respHeaders.entrySet()) {
                    if (e.getKey() == null) continue;
                    res.headers.add(new KeyValue(e.getKey(), joinValues(e.getValue()), true));
                }
                InputStream in = res.code >= 400 ? conn.getErrorStream() : conn.getInputStream();
                ReadResult read = in == null ? new ReadResult(new byte[0], false) : readLimited(in, cancellation);
                if (isCancelled(cancellation)) {
                    return ApiResponse.failure("Request cancelled", System.currentTimeMillis() - start);
                }
                res.size = read.bytes.length;
                res.url = currentUrl;
                res.rawBytes = read.bytes;
                res.truncated = read.truncated;
                res.body = (res.isImage() || res.isBinary()) ? "" : new String(read.bytes, StandardCharsets.UTF_8);
                res.timeMs = System.currentTimeMillis() - start;
                return res;
            } catch (Exception e) {
                if (isCancelled(cancellation)) {
                    return ApiResponse.failure("Request cancelled", System.currentTimeMillis() - start);
                }
                String msg = e.getMessage();
                String text = e.getClass().getSimpleName() + (msg == null ? "" : ": " + msg);
                return ApiResponse.failure(text, System.currentTimeMillis() - start);
            } finally {
                if (cancellation != null) cancellation.setOnCancel(null);
                if (conn != null) conn.disconnect();
            }
        }
        return ApiResponse.failure("Redirect loop detected", System.currentTimeMillis() - start);
    }

    private static boolean isCancelled(Cancellation cancellation) {
        return cancellation != null && cancellation.isCancelled();
    }

    private static boolean sameOrigin(URL a, URL b) {
        return a.getProtocol().equalsIgnoreCase(b.getProtocol())
                && a.getHost().equalsIgnoreCase(b.getHost())
                && effectivePort(a) == effectivePort(b);
    }

    private static boolean isSchemeDowngrade(URL from, URL to) {
        return from.getProtocol().equalsIgnoreCase("https")
                && to.getProtocol().equalsIgnoreCase("http");
    }

    private static int effectivePort(URL u) {
        int port = u.getPort();
        return port >= 0 ? port : u.getDefaultPort();
    }

    private static void stripSensitiveHeaders(List<KeyValue> headers, Set<String> extraSensitive) {
        headers.removeIf(h -> {
            String lower = h.key.trim().toLowerCase(Locale.US);
            return lower.equals("authorization")
                    || lower.equals("proxy-authorization")
                    || lower.equals("cookie")
                    || h.secret
                    || (extraSensitive != null && extraSensitive.contains(lower));
        });
    }

    private static void stripBodyHeaders(List<KeyValue> headers) {
        headers.removeIf(h -> {
            String lower = h.key.trim().toLowerCase(Locale.US);
            return lower.equals("content-type")
                    || lower.equals("content-length")
                    || lower.equals("transfer-encoding")
                    || lower.equals("content-encoding");
        });
    }

    private void writeMultipart(HttpURLConnection conn, List<KeyValue> parts) throws IOException {
        String boundary = "----DroidPostman" + UUID.randomUUID().toString().replace("-", "");
        conn.setDoOutput(true);
        conn.setChunkedStreamingMode(0);
        conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);

        byte[] crlf = "\r\n".getBytes(StandardCharsets.UTF_8);
        try (OutputStream os = conn.getOutputStream()) {
            for (KeyValue part : parts) {
                String safeKey = escapeQuotes(part.key.trim());
                os.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
                if (part.isFile()) {
                    String filename = escapeQuotes(part.value == null || part.value.isEmpty() ? "file" : part.value);
                    String mime = files.mimeType(part.file);
                    String header = "Content-Disposition: form-data; name=\"" + safeKey
                            + "\"; filename=\"" + filename + "\"\r\n"
                            + "Content-Type: " + mime + "\r\n\r\n";
                    os.write(header.getBytes(StandardCharsets.UTF_8));
                    try (InputStream is = files.open(part.file)) {
                        byte[] buf = new byte[8192];
                        int n;
                        while ((n = is.read(buf)) > 0) os.write(buf, 0, n);
                    }
                    os.write(crlf);
                } else {
                    String header = "Content-Disposition: form-data; name=\"" + safeKey + "\"\r\n\r\n";
                    os.write(header.getBytes(StandardCharsets.UTF_8));
                    os.write((part.value == null ? "" : part.value).getBytes(StandardCharsets.UTF_8));
                    os.write(crlf);
                }
            }
            os.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        }
    }

    private static boolean isRedirect(int code) {
        return code == 301 || code == 302 || code == 303 || code == 307 || code == 308;
    }

    private static String escapeQuotes(String s) {
        return s.replace("\\", "_").replace("\"", "'").replace("\r", "").replace("\n", "");
    }

    private static String joinValues(List<String> values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(values.get(i));
        }
        return sb.toString();
    }

    private static final class ReadResult {
        final byte[] bytes;
        final boolean truncated;

        ReadResult(byte[] bytes, boolean truncated) {
            this.bytes = bytes;
            this.truncated = truncated;
        }
    }

    private static ReadResult readLimited(InputStream in, Cancellation cancellation) throws IOException {
        try (InputStream is = in) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            boolean truncated = false;
            int n;
            while ((n = is.read(buf)) > 0) {
                if (isCancelled(cancellation)) break;
                if (bos.size() + n > MAX_BYTES) {
                    bos.write(buf, 0, MAX_BYTES - bos.size());
                    truncated = true;
                    break;
                }
                bos.write(buf, 0, n);
            }
            if (!truncated && !isCancelled(cancellation) && bos.size() == MAX_BYTES) {
                truncated = is.read() != -1;
            }
            return new ReadResult(bos.toByteArray(), truncated);
        }
    }
}
