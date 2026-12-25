package com.icl.droidpostman.data;

import com.icl.droidpostman.domain.gateway.CollectionCodec;
import com.icl.droidpostman.domain.model.ApiRequest;
import com.icl.droidpostman.domain.model.AuthType;
import com.icl.droidpostman.domain.model.BodyType;
import com.icl.droidpostman.domain.model.KeyValue;
import com.icl.droidpostman.domain.model.RequestCollection;
import com.icl.droidpostman.domain.usecase.RequestAssembler;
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

    @Override public String encode(RequestCollection col, boolean includeSecrets) {
        try {
            JSONObject info = new JSONObject()
                    .put("_postman_id", col.id)
                    .put("name", col.name)
                    .put("schema", SCHEMA);
            JSONArray items = new JSONArray();
            java.util.Map<String, JSONArray> folders = new java.util.LinkedHashMap<>();
            for (ApiRequest r : col.requests) {
                JSONArray target = ensureFolderArray(items, folders, r.folder);
                target.put(encodeItem(r, includeSecrets));
            }
            JSONObject root = new JSONObject().put("info", info).put("item", items);
            if (!col.variables.isEmpty()) {
                root.put("variable", encodeVariables(col.variables, includeSecrets));
            }
            return root.toString(2);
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
            JSONObject rootAuth = resolveAuth(root.optJSONObject("auth"), null);
            readItems(items, "", rootAuth, col.requests);
            col.variables = decodeVariables(root.optJSONArray("variable"));
            return col;
        } catch (JSONException e) {
            throw new IOException("Invalid JSON: " + e.getMessage(), e);
        }
    }

    private static JSONObject encodeItem(ApiRequest r, boolean includeSecrets) throws JSONException {
        JSONObject req = new JSONObject()
                .put("method", r.method)
                .put("header", encodePairs(r.headers, includeSecrets, true))
                .put("url", encodeUrl(r, includeSecrets));
        JSONObject auth = encodeAuth(r, includeSecrets);
        if (auth != null) req.put("auth", auth);
        JSONObject body = encodeBody(r, includeSecrets);
        if (body != null) req.put("body", body);
        return new JSONObject().put("name", r.displayName()).put("request", req);
    }

    private static JSONObject encodeUrl(ApiRequest r, boolean includeSecrets) throws JSONException {
        String raw = includeSecrets ? r.url : RequestAssembler.maskSecrets(r.url);
        JSONObject url = new JSONObject().put("raw", raw);
        if (!r.params.isEmpty()) url.put("query", encodePairs(r.params, includeSecrets, false));
        return url;
    }

    private static JSONArray encodePairs(List<KeyValue> list, boolean includeSecrets, boolean isHeaders)
            throws JSONException {
        JSONArray arr = new JSONArray();
        for (KeyValue kv : list) {
            boolean mask = !includeSecrets
                    && (kv.secret || (isHeaders
                            ? RequestAssembler.isSensitiveHeaderName(kv.key)
                            : RequestAssembler.isSensitiveFieldName(kv.key)));
            JSONObject o = new JSONObject()
                    .put("key", kv.key)
                    .put("value", mask ? "" : kv.value)
                    .put("type", kv.isFile() ? "file" : "text");
            if (!kv.enabled) o.put("disabled", true);
            arr.put(o);
        }
        return arr;
    }

    private static JSONArray encodeVariables(List<KeyValue> vars, boolean includeSecrets) throws JSONException {
        JSONArray arr = new JSONArray();
        for (KeyValue kv : vars) {
            boolean mask = !includeSecrets
                    && (kv.secret || RequestAssembler.isSensitiveFieldName(kv.key));
            JSONObject o = new JSONObject()
                    .put("key", kv.key)
                    .put("value", mask ? "" : kv.value)
                    .put("type", kv.secret ? "secret" : "string");
            if (!kv.enabled) o.put("disabled", true);
            arr.put(o);
        }
        return arr;
    }

    private static List<KeyValue> decodeVariables(JSONArray arr) {
        List<KeyValue> out = new ArrayList<>();
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String k = o.optString("key", "").trim();
            if (k.isEmpty()) continue;
            String v = o.optString("value", "");
            boolean enabled = !o.optBoolean("disabled", false);
            boolean secret = "secret".equalsIgnoreCase(o.optString("type"));
            out.add(new KeyValue(k, v, enabled, null, secret));
        }
        return out;
    }

    private static JSONObject encodeAuth(ApiRequest r, boolean includeSecrets) throws JSONException {
        switch (r.authType) {
            case BEARER:
                return new JSONObject().put("type", "bearer")
                        .put("bearer", new JSONArray().put(kvObj("token", includeSecrets ? r.authA : "")));
            case BASIC:
                return new JSONObject().put("type", "basic")
                        .put("basic", new JSONArray()
                                .put(kvObj("username", r.authA))
                                .put(kvObj("password", includeSecrets ? r.authB : "")));
            case API_KEY:
                return new JSONObject().put("type", "apikey")
                        .put("apikey", new JSONArray()
                                .put(kvObj("key", r.authA))
                                .put(kvObj("value", includeSecrets ? r.authB : "")));
            default:
                return null;
        }
    }

    private static JSONObject kvObj(String key, String value) throws JSONException {
        return new JSONObject().put("key", key).put("value", value).put("type", "string");
    }

    private static JSONObject encodeBody(ApiRequest r, boolean includeSecrets) throws JSONException {
        switch (r.bodyType) {
            case JSON:
                return new JSONObject().put("mode", "raw").put("raw", includeSecrets ? r.body : RequestAssembler.maskSecrets(r.body))
                        .put("options", new JSONObject().put("raw", new JSONObject().put("language", "json")));
            case TEXT:
                return new JSONObject().put("mode", "raw")
                        .put("raw", includeSecrets ? r.body : RequestAssembler.maskSecrets(r.body));
            case FORM:
                return new JSONObject().put("mode", "urlencoded").put("urlencoded", encodePairs(r.form, includeSecrets, false));
            case MULTIPART:
                return new JSONObject().put("mode", "formdata").put("formdata", encodePairs(r.form, includeSecrets, false));
            default:
                return null;
        }
    }

    private static JSONObject resolveAuth(JSONObject own, JSONObject inherited) {
        if (own == null) return inherited;
        String type = own.optString("type", "").trim().toLowerCase(java.util.Locale.US);
        if (type.isEmpty() || "inherit".equals(type)) return inherited;
        if ("noauth".equals(type)) return null;
        return own;
    }

    private static JSONArray ensureFolderArray(JSONArray rootItems,
                                                 java.util.Map<String, JSONArray> folderIndex,
                                                 String folderPath) throws JSONException {
        if (folderPath == null || folderPath.trim().isEmpty()) return rootItems;
        String[] segments = folderPath.split("/");
        JSONArray parent = rootItems;
        StringBuilder key = new StringBuilder();
        for (String raw : segments) {
            String seg = raw.trim();
            if (seg.isEmpty()) continue;
            if (key.length() > 0) key.append(" / ");
            key.append(seg);
            String fullKey = key.toString();
            JSONArray existing = folderIndex.get(fullKey);
            if (existing != null) {
                parent = existing;
                continue;
            }
            JSONArray children = new JSONArray();
            parent.put(new JSONObject().put("name", seg).put("item", children));
            folderIndex.put(fullKey, children);
            parent = children;
        }
        return parent;
    }

    private static void readItems(JSONArray items, String prefix, JSONObject inheritedAuth, List<ApiRequest> out) {
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            String itemName = item.optString("name", "").trim();
            JSONArray children = item.optJSONArray("item");
            if (children != null) {
                String nextPrefix = prefix.isEmpty() ? itemName : (itemName.isEmpty() ? prefix : prefix + " / " + itemName);
                JSONObject folderAuth = resolveAuth(item.optJSONObject("auth"), inheritedAuth);
                readItems(children, nextPrefix, folderAuth, out);
                continue;
            }
            JSONObject reqObj = item.optJSONObject("request");
            if (reqObj == null) continue;
            out.add(decodeRequest(prefix, itemName, reqObj, inheritedAuth));
        }
    }

    private static ApiRequest decodeRequest(String folder, String name, JSONObject reqObj, JSONObject inheritedAuth) {
        ApiRequest r = new ApiRequest();
        r.id = UUID.randomUUID().toString();
        r.folder = folder == null ? "" : folder;
        r.name = name;
        r.method = reqObj.optString("method", "GET").toUpperCase();

        Object urlObj = reqObj.opt("url");
        if (urlObj instanceof String) {
            r.url = (String) urlObj;
        } else if (urlObj instanceof JSONObject) {
            JSONObject u = (JSONObject) urlObj;
            r.url = u.optString("raw", "");
            r.params = decodePairs(u.optJSONArray("query"), false);
            if (!r.params.isEmpty()) r.url = stripQuery(r.url);
        }

        r.headers = decodePairs(reqObj.optJSONArray("header"), true);
        decodeAuth(r, resolveAuth(reqObj.optJSONObject("auth"), inheritedAuth));
        decodeBody(r, reqObj.optJSONObject("body"));
        return r;
    }

    private static String stripQuery(String url) {
        int hash = url.indexOf('#');
        String base = hash >= 0 ? url.substring(0, hash) : url;
        String fragment = hash >= 0 ? url.substring(hash) : "";
        int q = base.indexOf('?');
        return (q >= 0 ? base.substring(0, q) : base) + fragment;
    }

    private static List<KeyValue> decodePairs(JSONArray arr, boolean isHeaders) {
        List<KeyValue> out = new ArrayList<>();
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String k = o.optString("key", "");
            String v = o.optString("value", "");
            boolean on = !o.optBoolean("disabled", false);
            boolean secret = isHeaders && RequestAssembler.isSensitiveHeaderName(k);
            if ("file".equals(o.optString("type"))) {
                Object src = o.opt("src");
                String label = src instanceof String ? (String) src : v;
                out.add(new KeyValue(k, label, false, null));
            } else {
                out.add(new KeyValue(k, v, on, null, secret));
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
            if ("query".equalsIgnoreCase(findAttr(auth.optJSONArray("apikey"), "in"))) {
                String key = findAttr(auth.optJSONArray("apikey"), "key");
                if (!key.isEmpty()) {
                    r.params.add(new KeyValue(key,
                            findAttr(auth.optJSONArray("apikey"), "value"), true, null, true));
                }
                return;
            }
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
            r.form = decodePairs(body.optJSONArray("urlencoded"), false);
        } else if ("formdata".equals(mode)) {
            r.bodyType = BodyType.MULTIPART;
            r.form = decodePairs(body.optJSONArray("formdata"), false);
        }
    }
}
