package com.icl.droidpostman.domain.model;

/** Optional proxy and TLS/SSL settings for staging servers and debugging proxies. */
public final class NetworkConfig {
    public boolean proxyEnabled;
    public String proxyHost = "";
    public int proxyPort = 8080;
    public boolean allowInsecureSsl;
    public String customCaPem = "";

    public boolean hasProxy() {
        return proxyEnabled
                && proxyHost != null
                && !proxyHost.trim().isEmpty()
                && proxyPort > 0
                && proxyPort <= 65535;
    }

    public boolean hasCustomCa() {
        return customCaPem != null && customCaPem.contains("BEGIN CERTIFICATE");
    }

    public boolean isCustomized() {
        return hasProxy() || allowInsecureSsl || hasCustomCa();
    }

    public NetworkConfig copy() {
        NetworkConfig c = new NetworkConfig();
        c.proxyEnabled = proxyEnabled;
        c.proxyHost = proxyHost == null ? "" : proxyHost;
        c.proxyPort = proxyPort;
        c.allowInsecureSsl = allowInsecureSsl;
        c.customCaPem = customCaPem == null ? "" : customCaPem;
        return c;
    }
}
