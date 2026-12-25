package com.icl.droidpostman.data;

import android.content.Context;
import android.content.SharedPreferences;
import com.icl.droidpostman.domain.model.NetworkConfig;

/** Stores optional proxy and TLS/SSL settings in SharedPreferences. */
public final class FileNetworkSettingsStore {
    private static final String PREFS = "droidpostman";
    private static final String K_PROXY_ON = "net_proxy_on";
    private static final String K_PROXY_HOST = "net_proxy_host";
    private static final String K_PROXY_PORT = "net_proxy_port";
    private static final String K_INSECURE_SSL = "net_insecure_ssl";
    private static final String K_CUSTOM_CA = "net_custom_ca";

    private final SharedPreferences prefs;

    public FileNetworkSettingsStore(Context context) {
        this.prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public NetworkConfig load() {
        NetworkConfig c = new NetworkConfig();
        c.proxyEnabled = prefs.getBoolean(K_PROXY_ON, false);
        c.proxyHost = prefs.getString(K_PROXY_HOST, "");
        c.proxyPort = prefs.getInt(K_PROXY_PORT, 8080);
        c.allowInsecureSsl = prefs.getBoolean(K_INSECURE_SSL, false);
        c.customCaPem = prefs.getString(K_CUSTOM_CA, "");
        return c;
    }

    public void save(NetworkConfig c) {
        if (c == null) return;
        prefs.edit()
                .putBoolean(K_PROXY_ON, c.proxyEnabled)
                .putString(K_PROXY_HOST, c.proxyHost == null ? "" : c.proxyHost.trim())
                .putInt(K_PROXY_PORT, c.proxyPort)
                .putBoolean(K_INSECURE_SSL, c.allowInsecureSsl)
                .putString(K_CUSTOM_CA, c.customCaPem == null ? "" : c.customCaPem)
                .apply();
    }
}
