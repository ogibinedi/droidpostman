package com.icl.droidpostman.domain.model;

public final class KeyValue {
    public String key;
    public String value;
    public boolean enabled;
    /** Content URI of an attached file (multipart only). Null for plain text values. */
    public String file;
    /** Marks sensitive values (tokens, passwords, keys) to mask in UI and optionally strip on export. */
    public boolean secret;

    public KeyValue(String key, String value, boolean enabled) {
        this(key, value, enabled, null, false);
    }

    public KeyValue(String key, String value, boolean enabled, String file) {
        this(key, value, enabled, file, false);
    }

    public KeyValue(String key, String value, boolean enabled, String file, boolean secret) {
        this.key = key;
        this.value = value;
        this.enabled = enabled;
        this.file = file;
        this.secret = secret;
    }

    public boolean isActive() {
        return enabled && key != null && !key.trim().isEmpty();
    }

    public boolean isFile() {
        return file != null && !file.isEmpty();
    }
}
