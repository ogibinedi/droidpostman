package com.icl.droidpostman.domain.model;

public enum BodyType {
    NONE("none", null),
    JSON("JSON", "application/json"),
    TEXT("Text", "text/plain"),
    FORM("Form urlencoded", "application/x-www-form-urlencoded"),
    MULTIPART("Multipart form-data", "multipart/form-data");

    public final String label;
    public final String contentType;

    BodyType(String label, String contentType) {
        this.label = label;
        this.contentType = contentType;
    }

    public boolean isTable() {
        return this == FORM || this == MULTIPART;
    }

    public static String[] labels() {
        BodyType[] v = values();
        String[] out = new String[v.length];
        for (int i = 0; i < v.length; i++) out[i] = v[i].label;
        return out;
    }
}
