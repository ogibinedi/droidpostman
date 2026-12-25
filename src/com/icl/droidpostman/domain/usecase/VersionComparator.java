package com.icl.droidpostman.domain.usecase;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Compares SemVer versions (with optional leading 'v') and optional +build suffix. */
public final class VersionComparator {
    private static final Pattern BUILD_SUFFIX = Pattern.compile("\\+(\\d+)");

    private VersionComparator() {}

    public static String normalize(String tagOrVersion) {
        if (tagOrVersion == null) return "0.0.0";
        String s = tagOrVersion.trim();
        if (s.startsWith("v") || s.startsWith("V")) s = s.substring(1);
        int plus = s.indexOf('+');
        if (plus >= 0) s = s.substring(0, plus);
        int dash = s.indexOf('-');
        if (dash >= 0) s = s.substring(0, dash);
        return s.trim();
    }

    public static int parseBuildCode(String text) {
        if (text == null) return 0;
        Matcher m = BUILD_SUFFIX.matcher(text);
        if (!m.find()) return 0;
        try {
            return Integer.parseInt(m.group(1));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static boolean isNewer(String remoteVersion, int remoteBuild,
                                  String localVersion, int localBuild) {
        int cmp = compareSemVer(normalize(remoteVersion), normalize(localVersion));
        if (cmp != 0) return cmp > 0;
        return remoteBuild > localBuild && localBuild > 0;
    }

    public static int compareSemVer(String a, String b) {
        String[] pa = a.split("\\.");
        String[] pb = b.split("\\.");
        int len = Math.max(pa.length, pb.length);
        for (int i = 0; i < len; i++) {
            int va = i < pa.length ? safeInt(pa[i]) : 0;
            int vb = i < pb.length ? safeInt(pb[i]) : 0;
            if (va != vb) return Integer.compare(va, vb);
        }
        return 0;
    }

    private static int safeInt(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
