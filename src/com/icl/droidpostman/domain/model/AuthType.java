package com.icl.droidpostman.domain.model;

public enum AuthType {
    NONE("No Auth"), BEARER("Bearer Token"), BASIC("Basic Auth"), API_KEY("API Key");

    public final String label;

    AuthType(String label) {
        this.label = label;
    }

    public static String[] labels() {
        AuthType[] v = values();
        String[] out = new String[v.length];
        for (int i = 0; i < v.length; i++) out[i] = v[i].label;
        return out;
    }
}
