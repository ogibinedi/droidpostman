package com.icl.droidpostman.data;

import android.content.Context;
import android.content.SharedPreferences;
import com.icl.droidpostman.domain.gateway.SecretCipher;
import com.icl.droidpostman.domain.model.ApiRequest;
import org.json.JSONException;
import org.json.JSONObject;

/** Persists the current request draft across Activity recreations and app restarts. */
public final class RequestDraftStore {
    private static final String PREFS = "droidpostman";
    private static final String KEY_DRAFT = "request_draft";

    private final SharedPreferences prefs;
    private final SecretCipher cipher;

    public RequestDraftStore(Context context, SecretCipher cipher) {
        this.prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.cipher = cipher;
    }

    public void save(ApiRequest request) {
        if (request == null) return;
        try {
            String json = JsonMapper.request(request, cipher).toString();
            prefs.edit().putString(KEY_DRAFT, json).apply();
        } catch (JSONException ignored) {
            // keep previous draft if serialization fails
        }
    }

    public ApiRequest load() {
        String raw = prefs.getString(KEY_DRAFT, null);
        if (raw == null || raw.isEmpty()) return null;
        try {
            return JsonMapper.request(new JSONObject(raw), cipher);
        } catch (JSONException e) {
            return null;
        }
    }

    public void clear() {
        prefs.edit().remove(KEY_DRAFT).apply();
    }
}
