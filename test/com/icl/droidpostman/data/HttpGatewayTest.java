package com.icl.droidpostman.data;

import com.icl.droidpostman.domain.gateway.FileSource;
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
        int port = server.getAddress().getPort();
        String base = "http://127.0.0.1:" + port;
        byte[] fakePng = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};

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

        server.createContext("/slow", ex -> {
            try {
                Thread.sleep(2500);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            send(ex, 200, "text/plain", "late".getBytes(StandardCharsets.UTF_8));
        });

        server.start();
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

            // Timeout produces clean error response
            ApiResponse slowRes = gw.execute(new PreparedRequest("GET", base + "/slow",
                    Collections.emptyList(), null, null, 1000, true));
            ok(slowRes.isError(), "timeout returns error");

            System.out.println("PASS: " + passed + " HTTP gateway assertions");
        } finally {
            server.stop(0);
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
