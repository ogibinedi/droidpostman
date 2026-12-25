package com.icl.droidpostman.domain.model;

public final class AppUpdate {
    public final String tag;
    public final String version;
    public final int buildCode;
    public final String apkName;
    public final String downloadUrl;
    public final long sizeBytes;
    public final String releaseNotes;
    public final String htmlUrl;

    public AppUpdate(String tag, String version, int buildCode, String apkName,
                     String downloadUrl, long sizeBytes, String releaseNotes, String htmlUrl) {
        this.tag = tag;
        this.version = version;
        this.buildCode = buildCode;
        this.apkName = apkName;
        this.downloadUrl = downloadUrl;
        this.sizeBytes = sizeBytes;
        this.releaseNotes = releaseNotes;
        this.htmlUrl = htmlUrl;
    }
}
