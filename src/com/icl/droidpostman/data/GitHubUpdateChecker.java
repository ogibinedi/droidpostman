package com.icl.droidpostman.data;

import com.icl.droidpostman.domain.gateway.UpdateChecker;
import com.icl.droidpostman.domain.model.AppUpdate;
import com.icl.droidpostman.domain.usecase.VersionComparator;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Queries GitHub Releases API for the latest DroidPostman APK release. */
public final class GitHubUpdateChecker implements UpdateChecker {
    private static final String LATEST_URL =
            "https://api.github.com/repos/ogibinedi/droidpostman/releases/latest";
    private static final int TIMEOUT_MS = 15_000;

    @Override public AppUpdate checkLatest() throws IOException {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(LATEST_URL).openConnection();
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", "DroidPostman");

            int code = conn.getResponseCode();
            if (code == 404) return null;
            if (code < 200 || code >= 300) {
                throw new IOException("GitHub API returned HTTP " + code);
            }
            String body = readText(conn.getInputStream());
            JSONObject root = new JSONObject(body);
            String tag = root.optString("tag_name", "").trim();
            String notes = root.optString("body", "").trim();
            String htmlUrl = root.optString("html_url", "");
            JSONArray assets = root.optJSONArray("assets");
            if (tag.isEmpty() || assets == null) return null;

            for (int i = 0; i < assets.length(); i++) {
                JSONObject a = assets.optJSONObject(i);
                if (a == null) continue;
                String name = a.optString("name", "");
                if (!name.toLowerCase(java.util.Locale.US).endsWith(".apk")) continue;
                String downloadUrl = a.optString("browser_download_url", "");
                if (!downloadUrl.startsWith("https://")) continue;
                long size = a.optLong("size", 0);
                String ver = VersionComparator.normalize(tag);
                int buildCode = VersionComparator.parseBuildCode(name);
                return new AppUpdate(tag, ver, buildCode, name, downloadUrl, size, notes, htmlUrl);
            }
            return null;
        } catch (JSONException e) {
            throw new IOException("Invalid release JSON: " + e.getMessage(), e);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String readText(InputStream in) throws IOException {
        try (InputStream is = in) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
