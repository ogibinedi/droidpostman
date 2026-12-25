package com.icl.droidpostman.data;

import com.icl.droidpostman.domain.model.ApiRequest;
import com.icl.droidpostman.domain.model.AuthType;
import com.icl.droidpostman.domain.model.BodyType;
import com.icl.droidpostman.domain.model.Environment;
import com.icl.droidpostman.domain.model.KeyValue;
import com.icl.droidpostman.domain.model.RequestCollection;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class JsonMapper {
    private JsonMapper() {}

    static JSONArray pairs(List<KeyValue> list) throws JSONException {
        JSONArray a = new JSONArray();
        for (KeyValue kv : list) {
            JSONObject o = new JSONObject().put("k", kv.key).put("v", kv.value).put("on", kv.enabled);
            if (kv.file != null) o.put("f", kv.file);
            if (kv.secret) o.put("sec", true);
            a.put(o);
        }
        return a;
    }

    static List<KeyValue> pairs(JSONArray a) {
        List<KeyValue> out = new ArrayList<>();
        if (a == null) return out;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) {
                String f = o.optString("f", "");
                out.add(new KeyValue(o.optString("k"), o.optString("v"), o.optBoolean("on", true),
                        f.isEmpty() ? null : f, o.optBoolean("sec", false)));
            }
        }
        return out;
    }

    static JSONObject request(ApiRequest r) throws JSONException {
        return new JSONObject()
                .put("id", r.id).put("name", r.name).put("method", r.method).put("url", r.url)
                .put("params", pairs(r.params)).put("headers", pairs(r.headers))
                .put("authType", r.authType.name()).put("authA", r.authA).put("authB", r.authB)
                .put("bodyType", r.bodyType.name()).put("body", r.body).put("form", pairs(r.form))
                .put("timeoutSec", r.timeoutSec).put("followRedirects", r.followRedirects)
                .put("createdAt", r.createdAt);
    }

    static ApiRequest request(JSONObject o) {
        ApiRequest r = new ApiRequest();
        r.id = o.optString("id", r.id);
        r.name = o.optString("name");
        r.method = o.optString("method", "GET");
        r.url = o.optString("url");
        r.params = pairs(o.optJSONArray("params"));
        r.headers = pairs(o.optJSONArray("headers"));
        r.authType = enumOf(AuthType.class, o.optString("authType"), AuthType.NONE);
        r.authA = o.optString("authA");
        r.authB = o.optString("authB");
        r.bodyType = enumOf(BodyType.class, o.optString("bodyType"), BodyType.NONE);
        r.body = o.optString("body");
        r.form = pairs(o.optJSONArray("form"));
        r.timeoutSec = Math.max(1, o.optInt("timeoutSec", 30));
        r.followRedirects = o.optBoolean("followRedirects", true);
        r.createdAt = o.optLong("createdAt", r.createdAt);
        return r;
    }

    static JSONObject collection(RequestCollection c) throws JSONException {
        JSONArray reqs = new JSONArray();
        for (ApiRequest r : c.requests) reqs.put(request(r));
        return new JSONObject().put("id", c.id).put("name", c.name).put("requests", reqs);
    }

    static RequestCollection collection(JSONObject o) {
        RequestCollection c = new RequestCollection(o.optString("name"));
        c.id = o.optString("id", c.id);
        JSONArray reqs = o.optJSONArray("requests");
        if (reqs != null) {
            for (int i = 0; i < reqs.length(); i++) {
                JSONObject ro = reqs.optJSONObject(i);
                if (ro != null) c.requests.add(request(ro));
            }
        }
        return c;
    }

    static JSONObject environment(Environment e) throws JSONException {
        return new JSONObject().put("id", e.id).put("name", e.name).put("vars", pairs(e.vars));
    }

    static Environment environment(JSONObject o) {
        Environment e = new Environment(o.optString("name"));
        e.id = o.optString("id", e.id);
        e.vars = pairs(o.optJSONArray("vars"));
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
