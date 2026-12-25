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
        testPassphraseCrypto();
        testAssertionsAndRunner();
        testOAuth2TokenHelper();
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

        // Spoofed local prefixes must still warn
        for (String spoof : new String[]{
                "http://10.evil.com/api",
                "http://localhost.evil.com/api",
                "http://127.evil.com/api",
                "http://192.168.evil.com/api",
                "http://172.32.0.1/api"}) {
            ApiRequest r = pubHttp.copy();
            r.url = spoof;
            ok(RequestAssembler.isInsecureAuth(r), "warn spoofed local host " + spoof);
        }

        // Real local IPv4/IPv6 allowed
        for (String local : new String[]{
                "http://127.0.0.1:8080/api",
                "http://10.0.0.5/api",
                "http://172.16.0.1/api",
                "http://[::1]:3000/api"}) {
            ApiRequest r = pubHttp.copy();
            r.url = local;
            ok(!RequestAssembler.isInsecureAuth(r), "allow real local host " + local);
        }

        // Manual Authorization header over non-local HTTP warns too
        ApiRequest manualAuth = new ApiRequest();
        manualAuth.url = "http://api.example.com/v1";
        manualAuth.headers.add(new KeyValue("Authorization", "Bearer tok", true));
        ok(RequestAssembler.isInsecureAuth(manualAuth), "warn manual Authorization header over http");

        // Fragment preserved after query params, and spoofed host defaults to https
        ApiRequest frag = new ApiRequest();
        frag.url = "https://example.com/p#top";
        frag.params.add(new KeyValue("q", "1", true));
        eq(new RequestAssembler().assemble(frag).url, "https://example.com/p?q=1#top", "query before fragment");

        ApiRequest fragWithQ = new ApiRequest();
        fragWithQ.url = "https://example.com/p?a=1#top";
        fragWithQ.params.add(new KeyValue("q", "2", true));
        eq(new RequestAssembler().assemble(fragWithQ).url, "https://example.com/p?a=1&q=2#top", "append query before fragment");

        ApiRequest spoofDefault = new ApiRequest();
        spoofDefault.url = "10.evil.com/api";
        eq(new RequestAssembler().assemble(spoofDefault).url, "https://10.evil.com/api", "spoofed local defaults to https");

        // Sensitive headers tracked for redirect stripping
        ApiRequest apiKeyReq = new ApiRequest();
        apiKeyReq.url = "https://api.example.com/x";
        apiKeyReq.authType = AuthType.API_KEY;
        apiKeyReq.authA = "X-Custom-Key";
        apiKeyReq.authB = "k123";
        apiKeyReq.headers.add(new KeyValue("Cookie", "a=1", true));
        apiKeyReq.headers.add(new KeyValue("X-API-Key", "manual-k", true));
        PreparedRequest apiKeyPrep = new RequestAssembler().assemble(apiKeyReq);
        ok(apiKeyPrep.sensitiveHeaders.contains("x-custom-key"), "api key marked sensitive");
        ok(apiKeyPrep.sensitiveHeaders.contains("cookie"), "cookie header marked sensitive");
        ok(apiKeyPrep.sensitiveHeaders.contains("x-api-key"), "manual X-API-Key marked sensitive");

        // Secret masking helpers for export (query string, JSON body, field names)
        ok(RequestAssembler.isSensitiveHeaderName("X-Auth-Token"), "X-Auth-Token is sensitive header");
        ok(RequestAssembler.isSensitiveFieldName("api_key"), "api_key is sensitive field");
        ok(RequestAssembler.isSensitiveFieldName("password"), "password is sensitive field");
        ok(!RequestAssembler.isSensitiveFieldName("username"), "username is not sensitive field");
        eq(RequestAssembler.maskSecrets("{\"user\":\"igoy\",\"password\":\"s\\\"ec\",\"token\":\"abc\"}"),
                "{\"user\":\"igoy\",\"password\":\"\",\"token\":\"\"}", "mask JSON body secrets");
        eq(RequestAssembler.maskSecrets("https://api.example.com/items?api_key=xyz&page=2#top"),
                "https://api.example.com/items?api_key=&page=2#top", "mask URL query secrets");
        String longToken = new String(new char[200000]).replace('\0', 'a');
        eq(RequestAssembler.maskSecrets("{\"token\":\"" + longToken + "\"}"),
                "{\"token\":\"\"}", "mask very long secret without stack overflow");
        eq(RequestAssembler.maskSecrets("password=abc&user=x"),
                "password=&user=x", "mask secret at start of text body");
        ok(RequestAssembler.isSensitiveFieldName("refreshToken"), "refreshToken is sensitive field");
        ok(RequestAssembler.isSensitiveFieldName("accessToken"), "accessToken is sensitive field");
        ok(RequestAssembler.isSensitiveFieldName("clientSecret"), "clientSecret is sensitive field");
        eq(RequestAssembler.maskSecrets("{\"refreshToken\":\"rt\",\"pin\":1234,\"token\":987654,\"ok\":42}"),
                "{\"refreshToken\":\"\",\"pin\":null,\"token\":null,\"ok\":42}",
                "mask camelCase and numeric JSON secrets");
        eq(RequestAssembler.maskSecrets("refreshToken=rt&otp=555111&user=igoy"),
                "refreshToken=&otp=&user=igoy",
                "mask camelCase and numeric form secrets");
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
        ok(!multiParsed.form.get(1).enabled, "curl @file disabled placeholder");

        // Bundled short flags (-sX, -sSLXPUT)
        ApiRequest bundled = parser.parse("curl -sX POST https://api.example.com/items");
        eq(bundled.method, "POST", "curl -sX method");
        eq(bundled.url, "https://api.example.com/items", "curl -sX url");

        ApiRequest bundledInline = parser.parse("curl -sSLXPUT https://api.example.com/items/1");
        eq(bundledInline.method, "PUT", "curl -sSLXPUT method");
        eq(bundledInline.url, "https://api.example.com/items/1", "curl -sSLXPUT url");

        // Options with values (--resolve) must not consume URL slot
        ApiRequest resolveParsed = parser.parse("curl --resolve example.com:443:1.2.3.4 https://example.com/ok");
        eq(resolveParsed.method, "GET", "curl --resolve method");
        eq(resolveParsed.url, "https://example.com/ok", "curl --resolve url");

        // @file warnings
        CurlParser.ParseResult dataFile = parser.parseDetailed("curl -d @body.json https://api.test/post");
        ok(!dataFile.warnings.isEmpty(), "curl -d @file warns");
        CurlParser.ParseResult formFile = parser.parseDetailed("curl -F file=@photo.png https://api.test/up");
        ok(!formFile.warnings.isEmpty(), "curl -F @file warns");
        CurlParser.ParseResult rawAt = parser.parseDetailed("curl --data-raw @literal https://api.test/post");
        ok(rawAt.warnings.isEmpty(), "curl --data-raw @literal does not warn");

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

        // Expires header (future keeps, past deletes) + snapshot/restore round-trip
        jar.saveFrom("https://api.example.com/",
                Collections.singletonList("exp_ok=1; Expires=Wed, 21 Oct 2035 07:28:00 GMT"));
        jar.saveFrom("https://api.example.com/",
                Collections.singletonList("exp_old=1; Expires=Wed, 21 Oct 2020 07:28:00 GMT"));
        eq(jar.count(), 3, "Expires keeps future and drops past");
        java.util.List<InMemoryCookieJar.Entry> snap = jar.snapshot();
        InMemoryCookieJar restored = new InMemoryCookieJar();
        restored.restore(snap);
        eq(restored.count(), 3, "snapshot/restore preserves active cookies");
        ok(restored.headerFor("https://api.example.com/tasks").contains("exp_ok=1"), "restored cookie replayed");
        ok(!jar.isPersistent(), "InMemoryCookieJar defaults non-persistent");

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
        json.rawBytes = json.body.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        ok(!json.isImage() && !json.isHtml() && !json.isBinary(), "json is text");

        ApiResponse pdf = new ApiResponse();
        pdf.headers.add(new KeyValue("Content-Type", "application/pdf", true));
        pdf.rawBytes = new byte[]{'%', 'P', 'D', 'F'};
        ok(pdf.isBinary() && !pdf.isImage(), "pdf detected as binary");

        ApiResponse problemJson = new ApiResponse();
        problemJson.headers.add(new KeyValue("Content-Type", "application/problem+json; charset=utf-8", true));
        problemJson.rawBytes = new byte[]{'{', '}'};
        ok(!problemJson.isBinary(), "+json treated as text");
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

    private static void testPassphraseCrypto() {
        try {
            String plain = "{\"name\":\"Prod\",\"values\":[{\"key\":\"tok\",\"value\":\"s3cr3t\"}]}";
            String enc = PassphraseCrypto.encrypt(plain, "hunter2!");
            ok(PassphraseCrypto.isEncrypted(enc), "encrypted envelope detected");
            ok(!enc.contains("s3cr3t"), "ciphertext hides secret");
            eq(PassphraseCrypto.decrypt(enc, "hunter2!"), plain, "decrypt round-trip");
            boolean wrongFailed = false;
            try {
                PassphraseCrypto.decrypt(enc, "wrong");
            } catch (Exception e) {
                wrongFailed = true;
            }
            ok(wrongFailed, "wrong passphrase rejected");
            boolean tamperFailed = false;
            try {
                String tampered = enc.substring(0, enc.length() - 2) + (enc.endsWith("A") ? "B" : "A") + "=";
                PassphraseCrypto.decrypt(tampered, "hunter2!");
            } catch (Exception e) {
                tamperFailed = true;
            }
            ok(tamperFailed, "tampered payload rejected");
        } catch (Exception e) {
            throw new AssertionError("PassphraseCrypto failed", e);
        }
    }

    private static void testAssertionsAndRunner() {
        ApiResponse res = new ApiResponse();
        res.code = 200;
        res.timeMs = 120;
        res.body = "{\"ok\":true,\"user\":{\"name\":\"igoy\"},\"items\":[{\"id\":1},{\"id\":2}]}";

        java.util.List<AssertionEvaluator.Result> checks = AssertionEvaluator.evaluate(res,
                "# comment\n"
                + "status == 200\n"
                + "time < 500\n"
                + "body contains igoy\n"
                + "json $.user.name == igoy\n"
                + "json $.items[1].id == 2\n"
                + "json $.missing exists");
        eq(checks.size(), 6, "parsed 6 assertions");
        ok(checks.get(0).passed, "status == 200 passes");
        ok(checks.get(1).passed, "time < 500 passes");
        ok(checks.get(2).passed, "body contains passes");
        ok(checks.get(3).passed, "json $.user.name == igoy passes");
        ok(checks.get(4).passed, "json $.items[1].id == 2 passes");
        ok(!checks.get(5).passed, "json $.missing exists fails");

        com.icl.droidpostman.domain.model.RequestCollection col =
                new com.icl.droidpostman.domain.model.RequestCollection("Suite");
        ApiRequest r1 = new ApiRequest();
        r1.name = "Ok";
        r1.url = "https://api.test/ok";
        r1.assertions = "status == 200";
        ApiRequest r2 = new ApiRequest();
        r2.name = "Fail";
        r2.url = "https://api.test/fail";
        r2.assertions = "status == 201";
        col.requests.add(r1);
        col.requests.add(r2);

        CollectionRunner runner = new CollectionRunner(req -> {
            ApiResponse out = new ApiResponse();
            out.code = 200;
            out.timeMs = 10;
            out.body = "{}";
            return out;
        });
        java.util.List<CollectionRunner.StepResult> results = runner.run(col, null, null, null);
        eq(results.size(), 2, "runner ran 2 requests");
        ok(results.get(0).passed, "runner step 1 passed");
        ok(!results.get(1).passed, "runner step 2 failed assertion");
    }

    private static void testOAuth2TokenHelper() {
        OAuth2TokenHelper.TokenRequest tr = new OAuth2TokenHelper.TokenRequest();
        tr.grantType = "client_credentials";
        tr.clientId = "cid";
        tr.clientSecret = "csec";
        tr.scope = "read write";
        eq(OAuth2TokenHelper.buildFormBody(tr),
                "grant_type=client_credentials&client_id=cid&client_secret=csec&scope=read+write",
                "oauth2 form body");

        OAuth2TokenHelper.TokenResult ok = OAuth2TokenHelper.parseTokenResponse(200,
                "{\"access_token\":\"at_123\",\"refresh_token\":\"rt_456\",\"expires_in\":3600}");
        ok(!ok.isError(), "oauth2 parse ok");
        eq(ok.accessToken, "at_123", "oauth2 access_token");
        eq(ok.refreshToken, "rt_456", "oauth2 refresh_token");
        eq(ok.expiresIn, "3600", "oauth2 expires_in");

        OAuth2TokenHelper.TokenResult fail = OAuth2TokenHelper.parseTokenResponse(401,
                "{\"error\":\"invalid_client\",\"error_description\":\"Bad secret\"}");
        ok(fail.isError() && fail.error.equals("Bad secret"), "oauth2 parse error");
    }
}
