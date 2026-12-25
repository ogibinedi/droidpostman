package com.icl.droidpostman.domain.model;

public final class KeyValue {
    public String key;
    public String value;
    public boolean enabled;
    /** Content URI of an attached file (multipart only). Null for plain text values. */
    public String file;

    public KeyValue(String key, String value, boolean enabled) {
        this(key, value, enabled, null);
    }

    public KeyValue(String key, String value, boolean enabled, String file) {
        this.key = key;
        this.value = value;
        this.enabled = enabled;
        this.file = file;
    }

    public boolean isActive() {
        return enabled && key != null && !key.trim().isEmpty();
    }

    public boolean isFile() {
        return file != null && !file.isEmpty();
    }
}
