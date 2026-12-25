package com.icl.droidpostman.data;

import com.icl.droidpostman.domain.gateway.EnvironmentCodec;
import com.icl.droidpostman.domain.model.Environment;
import com.icl.droidpostman.domain.model.KeyValue;
import java.io.IOException;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Encodes and decodes DroidPostman and Postman environment JSON files. */
public final class JsonEnvironmentCodec implements EnvironmentCodec {
    @Override public String encode(Environment env, boolean includeSecrets) {
        try {
            JSONArray values = new JSONArray();
            for (KeyValue kv : env.vars) {
                boolean mask = kv.secret && !includeSecrets;
                values.put(new JSONObject()
                        .put("key", kv.key)
                        .put("value", mask ? "" : kv.value)
                        .put("type", kv.secret ? "secret" : "default")
                        .put("enabled", kv.enabled));
            }
            return new JSONObject()
                    .put("id", env.id)
                    .put("name", env.name)
                    .put("values", values)
                    .put("_postman_variable_scope", "environment")
                    .toString(2);
        } catch (JSONException e) {
            throw new IllegalStateException("Cannot encode environment", e);
        }
    }

    @Override public Environment decode(String text) throws IOException {
        if (text == null || text.trim().isEmpty()) throw new IOException("Environment JSON is empty");
        try {
            JSONObject root = new JSONObject(text.trim());
            String name = root.optString("name", "").trim();
            if (name.isEmpty()) name = "Imported environment";
            Environment env = new Environment(name);
            env.id = UUID.randomUUID().toString();
            JSONArray arr = root.optJSONArray("values");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    boolean secret = "secret".equals(o.optString("type"));
                    env.vars.add(new KeyValue(
                            o.optString("key", ""),
                            o.optString("value", ""),
                            o.optBoolean("enabled", true),
                            null,
                            secret));
                }
            } else {
                env.vars = JsonMapper.pairs(root.optJSONArray("vars"));
            }
            return env;
        } catch (JSONException e) {
            throw new IOException("Invalid JSON: " + e.getMessage(), e);
        }
    }
}
