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
import java.util.List;
import java.util.Map;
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
        long start = System.currentTimeMillis();
        String currentUrl = req.url;
        String method = req.method;
        boolean sendBody = true;

        for (int hops = 0; hops <= MAX_REDIRECTS; hops++) {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(currentUrl).openConnection();
                conn.setConnectTimeout(req.timeoutMs);
                conn.setReadTimeout(req.timeoutMs);
                conn.setInstanceFollowRedirects(false);
                conn.setRequestMethod(method);
                boolean hasCookieHeader = false;
                for (KeyValue h : req.headers) {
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
                    currentUrl = new URL(new URL(currentUrl), location).toString();
                    if (code == 303 || ((code == 301 || code == 302) && method.equals("POST"))) {
                        method = "GET";
                        sendBody = false;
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
                byte[] bytes = in == null ? new byte[0] : readLimited(in);
                res.size = bytes.length;
                res.url = currentUrl;
                res.rawBytes = bytes;
                res.body = res.isImage() ? "" : new String(bytes, StandardCharsets.UTF_8);
                res.timeMs = System.currentTimeMillis() - start;
                return res;
            } catch (Exception e) {
                String msg = e.getMessage();
                String text = e.getClass().getSimpleName() + (msg == null ? "" : ": " + msg);
                return ApiResponse.failure(text, System.currentTimeMillis() - start);
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        return ApiResponse.failure("Redirect loop detected", System.currentTimeMillis() - start);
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

    private static byte[] readLimited(InputStream in) throws IOException {
        try (InputStream is = in) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) {
                if (bos.size() + n > MAX_BYTES) {
                    bos.write(buf, 0, MAX_BYTES - bos.size());
                    break;
                }
                bos.write(buf, 0, n);
            }
            return bos.toByteArray();
        }
    }
}
