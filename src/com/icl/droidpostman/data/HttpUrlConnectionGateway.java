package com.icl.droidpostman.data;

import com.icl.droidpostman.domain.gateway.CookieJar;
import com.icl.droidpostman.domain.gateway.FileSource;
import com.icl.droidpostman.domain.gateway.HttpGateway;
import com.icl.droidpostman.domain.model.ApiResponse;
import com.icl.droidpostman.domain.model.KeyValue;
import com.icl.droidpostman.domain.model.NetworkConfig;
import com.icl.droidpostman.domain.model.PreparedRequest;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

public final class HttpUrlConnectionGateway implements HttpGateway {
    private static final int MAX_BYTES = 5 * 1024 * 1024;
    private static final int MAX_REDIRECTS = 10;
    private final FileSource files;
    private final CookieJar cookies;
    private final Supplier<NetworkConfig> network;

    public HttpUrlConnectionGateway(FileSource files, CookieJar cookies) {
        this(files, cookies, null);
    }

    public HttpUrlConnectionGateway(FileSource files, CookieJar cookies, Supplier<NetworkConfig> network) {
        this.files = files;
        this.cookies = cookies;
        this.network = network;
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
        NetworkConfig net = network == null ? null : network.get();

        for (int hops = 0; hops <= MAX_REDIRECTS; hops++) {
            if (isCancelled(cancellation)) {
                return ApiResponse.failure("Request cancelled", System.currentTimeMillis() - start);
            }
            HttpURLConnection conn = null;
            try {
                URL target = new URL(currentUrl);
                if (net != null && net.hasProxy()) {
                    Proxy proxy = new Proxy(Proxy.Type.HTTP,
                            new InetSocketAddress(net.proxyHost.trim(), net.proxyPort));
                    conn = (HttpURLConnection) target.openConnection(proxy);
                } else {
                    conn = (HttpURLConnection) target.openConnection();
                }
                if (conn instanceof HttpsURLConnection && net != null) {
                    applyTls((HttpsURLConnection) conn, net);
                }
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

    private static void applyTls(HttpsURLConnection conn, NetworkConfig net) throws Exception {
        if (net.allowInsecureSsl) {
            X509TrustManager trustAll = new X509TrustManager() {
                @Override public void checkClientTrusted(X509Certificate[] chain, String authType) {}
                @Override public void checkServerTrusted(X509Certificate[] chain, String authType) {}
                @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
            };
            SSLContext sc = SSLContext.getInstance("TLS");
            sc.init(null, new TrustManager[]{trustAll}, new SecureRandom());
            conn.setSSLSocketFactory(sc.getSocketFactory());
            conn.setHostnameVerifier((hostname, session) -> true);
        } else if (net.hasCustomCa()) {
            conn.setSSLSocketFactory(socketFactoryWithCustomCa(net.customCaPem));
        }
    }

    public static int countPemCertificates(String pem) {
        if (pem == null || pem.trim().isEmpty()) return 0;
        try {
            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            Collection<? extends Certificate> certs = cf.generateCertificates(
                    new ByteArrayInputStream(pem.getBytes(StandardCharsets.UTF_8)));
            return certs.size();
        } catch (Exception e) {
            return 0;
        }
    }

    private static SSLSocketFactory socketFactoryWithCustomCa(String pem) throws Exception {
        CertificateFactory cf = CertificateFactory.getInstance("X.509");
        Collection<? extends Certificate> certs = cf.generateCertificates(
                new ByteArrayInputStream(pem.getBytes(StandardCharsets.UTF_8)));
        if (certs.isEmpty()) throw new IllegalArgumentException("No valid X.509 certificates in custom CA PEM");

        KeyStore customKs = KeyStore.getInstance(KeyStore.getDefaultType());
        customKs.load(null, null);
        int idx = 0;
        for (Certificate cert : certs) customKs.setCertificateEntry("ca-" + (idx++), cert);

        TrustManagerFactory customTmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        customTmf.init(customKs);
        TrustManagerFactory defaultTmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        defaultTmf.init((KeyStore) null);

        X509TrustManager customTm = firstX509(customTmf.getTrustManagers());
        X509TrustManager defaultTm = firstX509(defaultTmf.getTrustManagers());
        X509TrustManager composite = new X509TrustManager() {
            @Override public void checkClientTrusted(X509Certificate[] chain, String authType)
                    throws CertificateException {
                defaultTm.checkClientTrusted(chain, authType);
            }

            @Override public void checkServerTrusted(X509Certificate[] chain, String authType)
                    throws CertificateException {
                try {
                    defaultTm.checkServerTrusted(chain, authType);
                } catch (CertificateException primary) {
                    customTm.checkServerTrusted(chain, authType);
                }
            }

            @Override public X509Certificate[] getAcceptedIssuers() {
                X509Certificate[] a = defaultTm.getAcceptedIssuers();
                X509Certificate[] b = customTm.getAcceptedIssuers();
                X509Certificate[] out = new X509Certificate[a.length + b.length];
                System.arraycopy(a, 0, out, 0, a.length);
                System.arraycopy(b, 0, out, a.length, b.length);
                return out;
            }
        };

        SSLContext sc = SSLContext.getInstance("TLS");
        sc.init(null, new TrustManager[]{composite}, new SecureRandom());
        return sc.getSocketFactory();
    }

    private static X509TrustManager firstX509(TrustManager[] list) {
        for (TrustManager tm : list) {
            if (tm instanceof X509TrustManager) return (X509TrustManager) tm;
        }
        throw new IllegalStateException("No X509TrustManager available");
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
