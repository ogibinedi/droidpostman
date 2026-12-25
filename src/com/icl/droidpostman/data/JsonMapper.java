package com.icl.droidpostman.data;

import com.icl.droidpostman.domain.gateway.SecretCipher;
import com.icl.droidpostman.domain.model.ApiRequest;
import com.icl.droidpostman.domain.model.AuthType;
import com.icl.droidpostman.domain.model.BodyType;
import com.icl.droidpostman.domain.model.Environment;
import com.icl.droidpostman.domain.model.KeyValue;
import com.icl.droidpostman.domain.model.RequestCollection;
import com.icl.droidpostman.domain.usecase.RequestAssembler;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class JsonMapper {
    private JsonMapper() {}

    static JSONArray pairs(List<KeyValue> list, SecretCipher cipher) throws JSONException {
        return pairs(list, cipher, false);
    }

    static JSONArray pairs(List<KeyValue> list, SecretCipher cipher, boolean protectSensitiveHeaders) throws JSONException {
        JSONArray a = new JSONArray();
        for (KeyValue kv : list) {
            boolean encrypt = kv.secret || (protectSensitiveHeaders && RequestAssembler.isSensitiveHeaderName(kv.key));
            String value = encrypt && cipher != null ? cipher.encrypt(kv.value) : kv.value;
            JSONObject o = new JSONObject().put("k", kv.key).put("v", value).put("on", kv.enabled);
            if (kv.file != null) o.put("f", kv.file);
            if (kv.secret || encrypt) o.put("sec", true);
            a.put(o);
        }
        return a;
    }

    static List<KeyValue> pairs(JSONArray a) {
        return pairs(a, null, false);
    }

    static List<KeyValue> pairs(JSONArray a, SecretCipher cipher) {
        return pairs(a, cipher, false);
    }

    static List<KeyValue> pairs(JSONArray a, SecretCipher cipher, boolean protectSensitiveHeaders) {
        List<KeyValue> out = new ArrayList<>();
        if (a == null) return out;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) {
                String k = o.optString("k");
                String f = o.optString("f", "");
                boolean secret = o.optBoolean("sec", false)
                        || (protectSensitiveHeaders && RequestAssembler.isSensitiveHeaderName(k));
                String val = o.optString("v");
                if (secret && cipher != null) val = cipher.decrypt(val);
                out.add(new KeyValue(k, val, o.optBoolean("on", true),
                        f.isEmpty() ? null : f, secret));
            }
        }
        return out;
    }

    static JSONObject request(ApiRequest r, SecretCipher cipher) throws JSONException {
        String authA = r.authA;
        String authB = r.authB;
        if (cipher != null) {
            if (r.authType == AuthType.BEARER) authA = cipher.encrypt(authA);
            else if (r.authType == AuthType.BASIC || r.authType == AuthType.API_KEY) authB = cipher.encrypt(authB);
        }
        return new JSONObject()
                .put("id", r.id).put("name", r.name).put("folder", r.folder == null ? "" : r.folder)
                .put("method", r.method).put("url", r.url)
                .put("params", pairs(r.params, cipher)).put("headers", pairs(r.headers, cipher, true))
                .put("authType", r.authType.name()).put("authA", authA).put("authB", authB)
                .put("bodyType", r.bodyType.name()).put("body", r.body).put("form", pairs(r.form, cipher))
                .put("timeoutSec", r.timeoutSec).put("followRedirects", r.followRedirects)
                .put("assertions", r.assertions == null ? "" : r.assertions)
                .put("createdAt", r.createdAt);
    }

    static ApiRequest request(JSONObject o, SecretCipher cipher) {
        ApiRequest r = new ApiRequest();
        r.id = o.optString("id", r.id);
        r.name = o.optString("name");
        r.folder = o.optString("folder", "");
        r.method = o.optString("method", "GET");
        r.url = o.optString("url");
        r.params = pairs(o.optJSONArray("params"), cipher);
        r.headers = pairs(o.optJSONArray("headers"), cipher, true);
        r.authType = enumOf(AuthType.class, o.optString("authType"), AuthType.NONE);
        r.authA = o.optString("authA");
        r.authB = o.optString("authB");
        if (cipher != null) {
            if (r.authType == AuthType.BEARER) r.authA = cipher.decrypt(r.authA);
            else if (r.authType == AuthType.BASIC || r.authType == AuthType.API_KEY) r.authB = cipher.decrypt(r.authB);
        }
        r.bodyType = enumOf(BodyType.class, o.optString("bodyType"), BodyType.NONE);
        r.body = o.optString("body");
        r.form = pairs(o.optJSONArray("form"), cipher);
        r.timeoutSec = Math.max(1, o.optInt("timeoutSec", 30));
        r.followRedirects = o.optBoolean("followRedirects", true);
        r.assertions = o.optString("assertions", "");
        r.createdAt = o.optLong("createdAt", r.createdAt);
        return r;
    }

    static JSONObject collection(RequestCollection c, SecretCipher cipher) throws JSONException {
        JSONArray reqs = new JSONArray();
        for (ApiRequest r : c.requests) reqs.put(request(r, cipher));
        JSONObject out = new JSONObject().put("id", c.id).put("name", c.name).put("requests", reqs);
        if (!c.variables.isEmpty()) out.put("variables", pairs(c.variables, cipher));
        return out;
    }

    static RequestCollection collection(JSONObject o, SecretCipher cipher) {
        RequestCollection c = new RequestCollection(o.optString("name"));
        c.id = o.optString("id", c.id);
        JSONArray reqs = o.optJSONArray("requests");
        if (reqs != null) {
            for (int i = 0; i < reqs.length(); i++) {
                JSONObject ro = reqs.optJSONObject(i);
                if (ro != null) c.requests.add(request(ro, cipher));
            }
        }
        c.variables = pairs(o.optJSONArray("variables"), cipher);
        return c;
    }

    static JSONObject environment(Environment e, SecretCipher cipher) throws JSONException {
        return new JSONObject().put("id", e.id).put("name", e.name).put("vars", pairs(e.vars, cipher));
    }

    static Environment environment(JSONObject o, SecretCipher cipher) {
        Environment e = new Environment(o.optString("name"));
        e.id = o.optString("id", e.id);
        e.vars = pairs(o.optJSONArray("vars"), cipher);
        return e;
    }

    private static <E extends Enum<E>> E enumOf(Class<E> type, String name, E fallback) {
        try {
            return Enum.valueOf(type, name);
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }
}
