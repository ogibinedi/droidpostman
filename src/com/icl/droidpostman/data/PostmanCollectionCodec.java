package com.icl.droidpostman.data;

import com.icl.droidpostman.domain.gateway.CollectionCodec;
import com.icl.droidpostman.domain.model.ApiRequest;
import com.icl.droidpostman.domain.model.AuthType;
import com.icl.droidpostman.domain.model.BodyType;
import com.icl.droidpostman.domain.model.KeyValue;
import com.icl.droidpostman.domain.model.RequestCollection;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Encodes and decodes Postman Collection v2.1 JSON. */
public final class PostmanCollectionCodec implements CollectionCodec {
    private static final String SCHEMA =
            "https://schema.getpostman.com/json/collection/v2.1.0/collection.json";

    @Override public String encode(RequestCollection col) {
        try {
            JSONObject info = new JSONObject()
                    .put("_postman_id", col.id)
                    .put("name", col.name)
                    .put("schema", SCHEMA);
            JSONArray items = new JSONArray();
            for (ApiRequest r : col.requests) {
                items.put(encodeItem(r));
            }
            return new JSONObject().put("info", info).put("item", items).toString(2);
        } catch (JSONException e) {
            throw new IllegalStateException("Cannot encode Postman collection", e);
        }
    }

    @Override public RequestCollection decode(String text) throws IOException {
        if (text == null || text.trim().isEmpty()) throw new IOException("Collection JSON is empty");
        try {
            JSONObject root = new JSONObject(text.trim());
            JSONObject info = root.optJSONObject("info");
            String name = info != null ? info.optString("name", "").trim() : "";
            if (name.isEmpty()) name = "Imported collection";
            RequestCollection col = new RequestCollection(name);
            JSONArray items = root.optJSONArray("item");
            if (items == null) throw new IOException("Not a Postman collection (missing \"item\" array)");
            readItems(items, "", col.requests);
            return col;
        } catch (JSONException e) {
            throw new IOException("Invalid JSON: " + e.getMessage(), e);
        }
    }

    private static JSONObject encodeItem(ApiRequest r) throws JSONException {
        JSONObject req = new JSONObject()
                .put("method", r.method)
                .put("header", encodePairs(r.headers))
                .put("url", encodeUrl(r));
        JSONObject auth = encodeAuth(r);
        if (auth != null) req.put("auth", auth);
        JSONObject body = encodeBody(r);
        if (body != null) req.put("body", body);
        return new JSONObject().put("name", r.displayName()).put("request", req);
    }

    private static JSONObject encodeUrl(ApiRequest r) throws JSONException {
        String raw = r.url;
        JSONObject url = new JSONObject().put("raw", raw);
        if (!r.params.isEmpty()) url.put("query", encodePairs(r.params));
        return url;
    }

    private static JSONArray encodePairs(List<KeyValue> list) throws JSONException {
        JSONArray arr = new JSONArray();
        for (KeyValue kv : list) {
            JSONObject o = new JSONObject()
                    .put("key", kv.key)
                    .put("value", kv.value)
                    .put("type", kv.isFile() ? "file" : "text");
            if (!kv.enabled) o.put("disabled", true);
            arr.put(o);
        }
        return arr;
    }

    private static JSONObject encodeAuth(ApiRequest r) throws JSONException {
        switch (r.authType) {
            case BEARER:
                return new JSONObject().put("type", "bearer")
                        .put("bearer", new JSONArray().put(kvObj("token", r.authA)));
            case BASIC:
                return new JSONObject().put("type", "basic")
                        .put("basic", new JSONArray()
                                .put(kvObj("username", r.authA))
                                .put(kvObj("password", r.authB)));
            case API_KEY:
                return new JSONObject().put("type", "apikey")
                        .put("apikey", new JSONArray()
                                .put(kvObj("key", r.authA))
                                .put(kvObj("value", r.authB)));
            default:
                return null;
        }
    }

    private static JSONObject kvObj(String key, String value) throws JSONException {
        return new JSONObject().put("key", key).put("value", value).put("type", "string");
    }

    private static JSONObject encodeBody(ApiRequest r) throws JSONException {
        switch (r.bodyType) {
            case JSON:
                return new JSONObject().put("mode", "raw").put("raw", r.body)
                        .put("options", new JSONObject().put("raw", new JSONObject().put("language", "json")));
            case TEXT:
                return new JSONObject().put("mode", "raw").put("raw", r.body);
            case FORM:
                return new JSONObject().put("mode", "urlencoded").put("urlencoded", encodePairs(r.form));
            case MULTIPART:
                return new JSONObject().put("mode", "formdata").put("formdata", encodePairs(r.form));
            default:
                return null;
        }
    }

    private static void readItems(JSONArray items, String prefix, List<ApiRequest> out) {
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            String itemName = item.optString("name", "").trim();
            String fullName = prefix.isEmpty() ? itemName : (itemName.isEmpty() ? prefix : prefix + " / " + itemName);
            JSONArray children = item.optJSONArray("item");
            if (children != null) {
                readItems(children, fullName, out);
                continue;
            }
            JSONObject reqObj = item.optJSONObject("request");
            if (reqObj == null) continue;
            out.add(decodeRequest(fullName, reqObj));
        }
    }

    private static ApiRequest decodeRequest(String name, JSONObject reqObj) {
        ApiRequest r = new ApiRequest();
        r.id = UUID.randomUUID().toString();
        r.name = name;
        r.method = reqObj.optString("method", "GET").toUpperCase();

        Object urlObj = reqObj.opt("url");
        if (urlObj instanceof String) {
            r.url = (String) urlObj;
        } else if (urlObj instanceof JSONObject) {
            JSONObject u = (JSONObject) urlObj;
            r.url = u.optString("raw", "");
            r.params = decodePairs(u.optJSONArray("query"));
            if (!r.params.isEmpty()) r.url = stripQuery(r.url);
        }

        r.headers = decodePairs(reqObj.optJSONArray("header"));
        decodeAuth(r, reqObj.optJSONObject("auth"));
        decodeBody(r, reqObj.optJSONObject("body"));
        return r;
    }

    private static String stripQuery(String url) {
        int q = url.indexOf('?');
        return q >= 0 ? url.substring(0, q) : url;
    }

    private static List<KeyValue> decodePairs(JSONArray arr) {
        List<KeyValue> out = new ArrayList<>();
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String k = o.optString("key", "");
            String v = o.optString("value", "");
            boolean on = !o.optBoolean("disabled", false);
            if ("file".equals(o.optString("type"))) {
                Object src = o.opt("src");
                String label = src instanceof String ? (String) src : v;
                out.add(new KeyValue(k, label, false, null));
            } else {
                out.add(new KeyValue(k, v, on));
            }
        }
        return out;
    }

    private static void decodeAuth(ApiRequest r, JSONObject auth) {
        if (auth == null) return;
        String type = auth.optString("type", "");
        if ("bearer".equals(type)) {
            r.authType = AuthType.BEARER;
            r.authA = findAttr(auth.optJSONArray("bearer"), "token");
        } else if ("basic".equals(type)) {
            r.authType = AuthType.BASIC;
            r.authA = findAttr(auth.optJSONArray("basic"), "username");
            r.authB = findAttr(auth.optJSONArray("basic"), "password");
        } else if ("apikey".equals(type)) {
            r.authType = AuthType.API_KEY;
            r.authA = findAttr(auth.optJSONArray("apikey"), "key");
            r.authB = findAttr(auth.optJSONArray("apikey"), "value");
        }
    }

    private static String findAttr(JSONArray arr, String key) {
        if (arr == null) return "";
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && key.equals(o.optString("key"))) return o.optString("value", "");
        }
        return "";
    }

    private static void decodeBody(ApiRequest r, JSONObject body) {
        if (body == null) return;
        String mode = body.optString("mode", "");
        if ("raw".equals(mode)) {
            r.body = body.optString("raw", "");
            JSONObject opts = body.optJSONObject("options");
            JSONObject rawOpts = opts != null ? opts.optJSONObject("raw") : null;
            String lang = rawOpts != null ? rawOpts.optString("language", "") : "";
            String trimmed = r.body.trim();
            boolean looksJson = "json".equalsIgnoreCase(lang) || trimmed.startsWith("{") || trimmed.startsWith("[");
            r.bodyType = looksJson ? BodyType.JSON : BodyType.TEXT;
        } else if ("urlencoded".equals(mode)) {
            r.bodyType = BodyType.FORM;
            r.form = decodePairs(body.optJSONArray("urlencoded"));
        } else if ("formdata".equals(mode)) {
            r.bodyType = BodyType.MULTIPART;
            r.form = decodePairs(body.optJSONArray("formdata"));
        }
    }
}
