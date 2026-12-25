package com.icl.droidpostman.domain.usecase;

import com.icl.droidpostman.data.InMemoryCookieJar;
import com.icl.droidpostman.domain.model.ApiRequest;
import com.icl.droidpostman.domain.model.ApiResponse;
import com.icl.droidpostman.domain.model.AuthType;
import com.icl.droidpostman.domain.model.BodyType;
import com.icl.droidpostman.domain.model.Environment;
import com.icl.droidpostman.domain.model.KeyValue;
import com.icl.droidpostman.domain.model.PreparedRequest;
import java.util.Arrays;
import java.util.Collections;
import java.util.Objects;

public final class DomainTest {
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

    public static void main(String[] args) {
        testJsonFormatter();
        testVariablesAndAssembly();
        testInsecureAuthCheck();
        testCurlRoundTrip();
        testCookieJar();
        testResponseDetection();
        testVersionComparator();
        System.out.println("PASS: " + passed + " domain assertions");
    }

    private static void testJsonFormatter() {
        String formatted = JsonFormatter.pretty(
                "{\"z\":1,\"url\":\"https:\\/\\/a.b\",\"empty\":{},\"arr\":[true,null]}");
        eq(formatted,
                "{\n  \"z\": 1,\n  \"url\": \"https:\\/\\/a.b\",\n  \"empty\": {},\n  \"arr\": [\n    true,\n    null\n  ]\n}",
                "JsonFormatter.pretty");
        eq(JsonFormatter.pretty("{broken"), null, "JsonFormatter invalid");
        eq(JsonFormatter.pretty("plain text"), null, "JsonFormatter plain");
    }

    private static void testVariablesAndAssembly() {
        Environment env = new Environment("local");
        env.vars.add(new KeyValue("base", "http://localhost:3000", true));
        env.vars.add(new KeyValue("tok", "abc", true, null, true));
        env.vars.add(new KeyValue("user", "igoy", true));

        ApiRequest req = new ApiRequest();
        req.method = "POST";
        req.url = "{{base}}/upload";
        req.authType = AuthType.BEARER;
        req.authA = "{{tok}}";
        req.bodyType = BodyType.MULTIPART;
        req.headers.add(new KeyValue("Content-Type", "multipart/form-data", true));
        req.form.add(new KeyValue("name", "{{user}}", true, null, true));
        req.form.add(new KeyValue("avatar", "photo.png", true, "content://media/{{user}}"));
        req.timeoutSec = 15;
        req.followRedirects = false;

        ApiRequest resolved = new VariableResolver().resolve(req, env);
        eq(resolved.url, "http://localhost:3000/upload", "resolve url");
        eq(resolved.form.get(0).value, "igoy", "resolve form text");
        eq(resolved.form.get(0).secret, true, "preserve secret flag on copy");
        eq(resolved.form.get(1).file, "content://media/{{user}}", "preserve file uri");

        PreparedRequest prep = new RequestAssembler().assemble(resolved);
        eq(prep.timeoutMs, 15000, "timeoutMs");
        eq(prep.followRedirects, false, "followRedirects");
        ok(prep.multipart != null && prep.multipart.size() == 2, "multipart parts");
        ok(prep.headers.stream().noneMatch(h -> h.key.equalsIgnoreCase("Content-Type")), "strip multipart CT");
        ok(prep.headers.stream().anyMatch(h -> h.key.equals("Authorization") && h.value.equals("Bearer abc")), "bearer hdr");

        ApiRequest formReq = new ApiRequest();
        formReq.method = "POST";
        formReq.url = "example.com/login";
        formReq.bodyType = BodyType.FORM;
        formReq.form.add(new KeyValue("a", "1 2", true));
        formReq.form.add(new KeyValue("off", "skip", false));
        formReq.form.add(new KeyValue("b", "x", true));
        PreparedRequest formPrep = new RequestAssembler().assemble(formReq);
        eq(formPrep.url, "https://example.com/login", "default https");
        eq(formPrep.body, "a=1+2&b=x", "form urlencoded");
    }

    private static void testInsecureAuthCheck() {
        ApiRequest pubHttp = new ApiRequest();
        pubHttp.url = "http://api.example.com/v1/me";
        pubHttp.authType = AuthType.BEARER;
        pubHttp.authA = "secret";
        ok(RequestAssembler.isInsecureAuth(pubHttp), "warn bearer over public http");

        ApiRequest pubHttps = pubHttp.copy();
        pubHttps.url = "https://api.example.com/v1/me";
        ok(!RequestAssembler.isInsecureAuth(pubHttps), "allow bearer over https");

        ApiRequest localHttp = pubHttp.copy();
        localHttp.url = "http://localhost:3000/api/tasks";
        ok(!RequestAssembler.isInsecureAuth(localHttp), "allow bearer on localhost http");

        ApiRequest lanHttp = pubHttp.copy();
        lanHttp.url = "http://192.168.1.10:8080/api";
        ok(!RequestAssembler.isInsecureAuth(lanHttp), "allow bearer on LAN http");

        ApiRequest noAuth = pubHttp.copy();
        noAuth.authType = AuthType.NONE;
        ok(!RequestAssembler.isInsecureAuth(noAuth), "allow unauthenticated public http");
    }

    private static void testCurlRoundTrip() {
        CurlParser parser = new CurlParser();
        ApiRequest parsed = parser.parse(
                "curl -X POST 'https://api.test/items' \\\n"
                + "  -H 'Authorization: Bearer mytok' \\\n"
                + "  -H 'Content-Type: application/json' \\\n"
                + "  -m 12 \\\n"
                + "  -d '{\"title\":\"hi\"}'");
        eq(parsed.method, "POST", "curl method");
        eq(parsed.url, "https://api.test/items", "curl url");
        eq(parsed.authType, AuthType.BEARER, "curl auth");
        eq(parsed.authA, "mytok", "curl token");
        eq(parsed.bodyType, BodyType.JSON, "curl bodyType");
        eq(parsed.timeoutSec, 12, "curl timeout");
        ok(parsed.headers.isEmpty(), "curl redundant CT dropped");

        ApiRequest formParsed = parser.parse("curl -d 'a=1&b=hello+world' https://api.test/form");
        eq(formParsed.method, "POST", "curl inferred POST");
        eq(formParsed.bodyType, BodyType.FORM, "curl form type");
        eq(formParsed.form.size(), 2, "curl form size");
        eq(formParsed.form.get(1).value, "hello world", "curl form decode");

        ApiRequest multiParsed = parser.parse("curl -F 'k=v' -F 'f=@pic.png' https://api.test/up");
        eq(multiParsed.bodyType, BodyType.MULTIPART, "curl multipart");
        eq(multiParsed.form.size(), 2, "curl multipart size");

        String built = new CurlBuilder().build(new RequestAssembler().assemble(parsed));
        ok(built.contains("curl -X POST") && built.contains("Bearer mytok") && built.contains("--data-raw"), "curl builder");
    }

    private static void testCookieJar() {
        InMemoryCookieJar jar = new InMemoryCookieJar();
        jar.saveFrom("https://api.example.com/auth/login", Arrays.asList(
                "sid=xyz123; Path=/; Secure",
                "scoped=1; Path=/auth",
                "shared=yes; Domain=.example.com; Path=/"));
        eq(jar.count(), 3, "cookie count after login");
        eq(jar.headerFor("https://api.example.com/auth/me"), "sid=xyz123; scoped=1; shared=yes", "https auth path");
        eq(jar.headerFor("https://api.example.com/tasks"), "sid=xyz123; shared=yes", "https root path");
        eq(jar.headerFor("http://api.example.com/tasks"), "shared=yes", "http omits Secure cookie");
        eq(jar.headerFor("https://sub.example.com/tasks"), "shared=yes", "subdomain gets Domain cookie");
        eq(jar.headerFor("https://other.org/tasks"), null, "other domain gets nothing");

        jar.saveFrom("https://api.example.com/auth/logout",
                Collections.singletonList("sid=; Path=/; Max-Age=0"));
        eq(jar.count(), 2, "Max-Age=0 deletes cookie");

        jar.clear();
        eq(jar.count(), 0, "clear removes all cookies");
    }

    private static void testResponseDetection() {
        ApiResponse img = new ApiResponse();
        img.headers.add(new KeyValue("Content-Type", "image/png", true));
        img.rawBytes = new byte[]{1, 2, 3};
        ok(img.isImage(), "detects image response");
        ok(!img.isHtml(), "image is not html");

        ApiResponse htmlByHeader = new ApiResponse();
        htmlByHeader.headers.add(new KeyValue("content-type", "text/html; charset=utf-8", true));
        htmlByHeader.body = "<p>Hello</p>";
        ok(htmlByHeader.isHtml(), "detects html by header");

        ApiResponse htmlByBody = new ApiResponse();
        htmlByBody.body = "<!DOCTYPE html><html><body>Hi</body></html>";
        ok(htmlByBody.isHtml(), "detects html by body");

        ApiResponse json = new ApiResponse();
        json.headers.add(new KeyValue("Content-Type", "application/json", true));
        json.body = "{\"ok\":true}";
        ok(!json.isImage() && !json.isHtml(), "json is neither image nor html");
    }

    private static void testVersionComparator() {
        eq(VersionComparator.normalize("v0.5.0+6"), "0.5.0", "normalize tag with build");
        eq(VersionComparator.parseBuildCode("DroidPostman-v0.5.0+6.apk"), 6, "parseBuildCode apk name");
        eq(VersionComparator.parseBuildCode("DroidPostman.apk"), 0, "parseBuildCode missing");
        ok(VersionComparator.isNewer("0.5.0", 6, "0.4.1", 5), "minor bump newer");
        ok(VersionComparator.isNewer("v1.0.0", 0, "0.9.9", 10), "major bump newer without build");
        ok(VersionComparator.isNewer("0.4.1", 6, "0.4.1", 5), "same semver higher build newer");
        ok(!VersionComparator.isNewer("0.4.1", 5, "0.4.1", 5), "equal version not newer");
        ok(!VersionComparator.isNewer("0.4.0", 4, "0.4.1", 5), "older version not newer");
    }
}
