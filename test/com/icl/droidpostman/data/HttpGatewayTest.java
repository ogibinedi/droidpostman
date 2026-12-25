package com.icl.droidpostman.data;

import com.icl.droidpostman.domain.gateway.FileSource;
import com.icl.droidpostman.domain.gateway.HttpGateway;
import com.icl.droidpostman.domain.model.ApiResponse;
import com.icl.droidpostman.domain.model.KeyValue;
import com.icl.droidpostman.domain.model.PreparedRequest;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;

public final class HttpGatewayTest {
    private static int passed;

    private static void eq(Object actual, Object expected, String name) {
        if (!Objects.equals(actual, expected)) {
            throw new AssertionError(name + ": expected <" + expected + "> but got <" + actual + ">");
        }
        passed++;
    }

    private static void ok(boolean cond, String name) {
        if (!cond) throw new AssertionError(name);
        passed++;
    }

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        HttpServer otherServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        int port = server.getAddress().getPort();
        int otherPort = otherServer.getAddress().getPort();
        String base = "http://127.0.0.1:" + port;
        String otherBase = "http://127.0.0.1:" + otherPort;
        byte[] fakePng = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        byte[] fakePdf = new byte[]{'%', 'P', 'D', 'F', '-', '1', '.', '4', (byte) 0xFF, 0x00};

        otherServer.createContext("/echo", ex -> {
            String auth = ex.getRequestHeaders().getFirst("Authorization");
            String apiKey = ex.getRequestHeaders().getFirst("X-API-Key");
            String cookie = ex.getRequestHeaders().getFirst("Cookie");
            String body = "auth=" + (auth == null ? "" : auth)
                    + ";key=" + (apiKey == null ? "" : apiKey)
                    + ";cookie=" + (cookie == null ? "" : cookie);
            send(ex, 200, "text/plain", body.getBytes(StandardCharsets.UTF_8));
        });

        server.createContext("/json", ex -> {
            String auth = ex.getRequestHeaders().getFirst("Authorization");
            String body = "{\"method\":\"" + ex.getRequestMethod() + "\",\"auth\":\"" + (auth == null ? "" : auth) + "\"}";
            send(ex, 200, "application/json", body.getBytes(StandardCharsets.UTF_8));
        });

        server.createContext("/login", ex -> {
            ex.getResponseHeaders().add("Set-Cookie", "sid=tok42; Path=/");
            send(ex, 200, "text/plain", "ok".getBytes(StandardCharsets.UTF_8));
        });

        server.createContext("/me", ex -> {
            String cookie = ex.getRequestHeaders().getFirst("Cookie");
            send(ex, 200, "text/plain", (cookie == null ? "none" : cookie).getBytes(StandardCharsets.UTF_8));
        });

        server.createContext("/redir", ex -> {
            ex.getResponseHeaders().add("Location", "/final");
            ex.sendResponseHeaders(302, -1);
            ex.close();
        });

        server.createContext("/final", ex ->
                send(ex, 200, "text/html", "<html><body>done</body></html>".getBytes(StandardCharsets.UTF_8)));

        server.createContext("/img", ex -> send(ex, 200, "image/png", fakePng));

        server.createContext("/pdf", ex -> send(ex, 200, "application/pdf", fakePdf));

        server.createContext("/big", ex -> {
            int size = (5 * 1024 * 1024) + 1024;
            byte[] chunk = new byte[8192];
            Arrays.fill(chunk, (byte) 'a');
            ex.getResponseHeaders().set("Content-Type", "text/plain");
            ex.sendResponseHeaders(200, size);
            try (OutputStream os = ex.getResponseBody()) {
                int remaining = size;
                while (remaining > 0) {
                    int n = Math.min(remaining, chunk.length);
                    os.write(chunk, 0, n);
                    remaining -= n;
                }
            }
        });

        server.createContext("/redir-cross", ex -> {
            ex.getResponseHeaders().add("Location", otherBase + "/echo");
            ex.sendResponseHeaders(302, -1);
            ex.close();
        });

        server.createContext("/echo-ct", ex -> {
            String ct = ex.getRequestHeaders().getFirst("Content-Type");
            send(ex, 200, "text/plain", (ct == null ? "none" : ct).getBytes(StandardCharsets.UTF_8));
        });

        server.createContext("/redir-post", ex -> {
            ex.getResponseHeaders().add("Location", "/echo-ct");
            ex.sendResponseHeaders(302, -1);
            ex.close();
        });

        server.createContext("/slow", ex -> {
            try {
                Thread.sleep(2500);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            send(ex, 200, "text/plain", "late".getBytes(StandardCharsets.UTF_8));
        });

        server.start();
        otherServer.start();
        try {
            FileSource files = new FileSource() {
                @Override public InputStream open(String uri) {
                    return new ByteArrayInputStream("file-bytes".getBytes(StandardCharsets.UTF_8));
                }

                @Override public String mimeType(String uri) {
                    return "text/plain";
                }
            };
            InMemoryCookieJar jar = new InMemoryCookieJar();
            HttpUrlConnectionGateway gw = new HttpUrlConnectionGateway(files, jar);

            // POST JSON + Bearer header
            ApiResponse postRes = gw.execute(new PreparedRequest(
                    "POST", base + "/json",
                    Arrays.asList(
                            new KeyValue("Authorization", "Bearer abc", true),
                            new KeyValue("Content-Type", "application/json", true)),
                    "{\"hi\":1}", null, 5000, true));
            eq(postRes.code, 200, "POST status");
            ok(postRes.body.contains("\"method\":\"POST\""), "POST echoed");
            ok(postRes.body.contains("\"auth\":\"Bearer abc\""), "Bearer header sent");

            // CookieJar stores and replays Set-Cookie automatically
            eq(gw.execute(new PreparedRequest("GET", base + "/login",
                    Collections.emptyList(), null, null, 5000, true)).code, 200, "login 200");
            eq(jar.count(), 1, "cookie stored");
            ApiResponse meRes = gw.execute(new PreparedRequest("GET", base + "/me",
                    Collections.emptyList(), null, null, 5000, true));
            eq(meRes.body, "sid=tok42", "cookie replayed");

            // Redirect disabled vs enabled + final URL tracked
            ApiResponse noRedir = gw.execute(new PreparedRequest("GET", base + "/redir",
                    Collections.emptyList(), null, null, 5000, false));
            eq(noRedir.code, 302, "redirect stopped when disabled");

            ApiResponse followed = gw.execute(new PreparedRequest("POST", base + "/redir",
                    Collections.emptyList(), "x", null, 5000, true));
            eq(followed.code, 200, "redirect followed");
            eq(followed.url, base + "/final", "final url updated after redirect");
            ok(followed.isHtml(), "final response detected as HTML");

            // Binary image response preserves rawBytes and skips UTF-8 body
            ApiResponse imgRes = gw.execute(new PreparedRequest("GET", base + "/img",
                    Collections.emptyList(), null, null, 5000, true));
            eq(imgRes.code, 200, "image status");
            ok(imgRes.isImage(), "detected as image");
            ok(Arrays.equals(imgRes.rawBytes, fakePng), "rawBytes lossless");
            eq(imgRes.body, "", "image body skipped");

            // Binary PDF preserves rawBytes and skips UTF-8 body
            ApiResponse pdfRes = gw.execute(new PreparedRequest("GET", base + "/pdf",
                    Collections.emptyList(), null, null, 5000, true));
            eq(pdfRes.code, 200, "pdf status");
            ok(pdfRes.isBinary(), "pdf detected as binary");
            ok(Arrays.equals(pdfRes.rawBytes, fakePdf), "pdf rawBytes lossless");
            eq(pdfRes.body, "", "pdf body skipped");

            // Response > 5 MB sets truncated flag
            ApiResponse bigRes = gw.execute(new PreparedRequest("GET", base + "/big",
                    Collections.emptyList(), null, null, 5000, true));
            eq(bigRes.code, 200, "big status");
            ok(bigRes.truncated, "big response marked truncated");
            eq(bigRes.size, (long) (5 * 1024 * 1024), "big response capped at 5 MB");

            // Cross-origin redirect strips Authorization, manual Cookie, and manual X-API-Key (via RequestAssembler)
            HttpUrlConnectionGateway crossGw = new HttpUrlConnectionGateway(files, new InMemoryCookieJar());
            ApiResponse crossRes = crossGw.execute(new PreparedRequest("GET", base + "/redir-cross",
                    Arrays.asList(
                            new KeyValue("Authorization", "Bearer secret", true),
                            new KeyValue("X-API-Key", "k123", true),
                            new KeyValue("Cookie", "manual=1", true)),
                    null, null, 5000, true, new HashSet<>(Arrays.asList("x-api-key"))));
            eq(crossRes.code, 200, "cross redirect status");
            eq(crossRes.body, "auth=;key=;cookie=", "cross redirect strips credentials");

            // Assembled request with unflagged manual X-API-Key also strips on cross-origin redirect
            com.icl.droidpostman.domain.model.ApiRequest manualKeyReq =
                    new com.icl.droidpostman.domain.model.ApiRequest();
            manualKeyReq.url = base + "/redir-cross";
            manualKeyReq.headers.add(new KeyValue("X-API-Key", "unflagged", true));
            PreparedRequest manualKeyPrep =
                    new com.icl.droidpostman.domain.usecase.RequestAssembler().assemble(manualKeyReq);
            ApiResponse manualKeyRes = crossGw.execute(manualKeyPrep);
            eq(manualKeyRes.body, "auth=;key=;cookie=", "cross redirect strips unflagged manual X-API-Key");

            // 302 POST->GET redirect strips Content-Type
            ApiResponse postRedir = gw.execute(new PreparedRequest("POST", base + "/redir-post",
                    Collections.singletonList(new KeyValue("Content-Type", "application/json", true)),
                    "{}", null, 5000, true));
            eq(postRedir.body, "none", "302 POST->GET strips Content-Type");

            // Cancellation aborts in-flight request
            HttpGateway.Cancellation cancel = new HttpGateway.Cancellation();
            new Thread(() -> {
                try {
                    Thread.sleep(200);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
                cancel.cancel();
            }).start();
            ApiResponse cancelled = gw.execute(new PreparedRequest("GET", base + "/slow",
                    Collections.emptyList(), null, null, 5000, true), cancel);
            ok(cancelled.isError() && cancelled.error.toLowerCase().contains("cancel"), "cancel aborts request");

            // HTTP proxy routing sends absolute URI through configured proxy
            HttpServer proxyServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            int proxyPort = proxyServer.getAddress().getPort();
            proxyServer.createContext("/", ex -> {
                send(ex, 200, "text/plain", ("PROXIED:" + ex.getRequestURI()).getBytes(StandardCharsets.UTF_8));
            });
            proxyServer.start();
            try {
                com.icl.droidpostman.domain.model.NetworkConfig cfg =
                        new com.icl.droidpostman.domain.model.NetworkConfig();
                cfg.proxyEnabled = true;
                cfg.proxyHost = "127.0.0.1";
                cfg.proxyPort = proxyPort;
                HttpUrlConnectionGateway proxyGw = new HttpUrlConnectionGateway(files, new InMemoryCookieJar(), () -> cfg);
                ApiResponse proxied = proxyGw.execute(new PreparedRequest("GET", "http://proxy-target.invalid/hello",
                        Collections.emptyList(), null, null, 5000, false));
                eq(proxied.code, 200, "proxy status");
                ok(proxied.body.startsWith("PROXIED:") && proxied.body.contains("proxy-target.invalid/hello"),
                        "request routed through HTTP proxy");
            } finally {
                proxyServer.stop(0);
            }

            // Timeout produces clean error response
            ApiResponse slowRes = gw.execute(new PreparedRequest("GET", base + "/slow",
                    Collections.emptyList(), null, null, 1000, true));
            ok(slowRes.isError(), "timeout returns error");

            System.out.println("PASS: " + passed + " HTTP gateway assertions");
        } finally {
            server.stop(0);
            otherServer.stop(0);
        }
    }

    private static void send(HttpExchange ex, int status, String contentType, byte[] data) throws IOException {
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.sendResponseHeaders(status, data.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(data);
        }
    }
}
