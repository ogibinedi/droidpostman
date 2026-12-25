package com.icl.droidpostman.data;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Downloads an update APK strictly over HTTPS and checks its ZIP/APK header. */
public final class ApkDownloader {
    public interface Progress {
        void onProgress(int percent);
    }

    private static final int TIMEOUT_MS = 30_000;
    private static final int MAX_REDIRECTS = 6;
    private static final long MAX_BYTES = 20L * 1024 * 1024;

    private ApkDownloader() {}

    public static void download(String url, File dest, Progress progress) throws IOException {
        String current = url;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            if (!current.startsWith("https://")) {
                throw new IOException("Refusing non-HTTPS update URL");
            }
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(current).openConnection();
                conn.setConnectTimeout(TIMEOUT_MS);
                conn.setReadTimeout(TIMEOUT_MS);
                conn.setInstanceFollowRedirects(false);
                conn.setRequestProperty("User-Agent", "DroidPostman");

                int code = conn.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String loc = conn.getHeaderField("Location");
                    if (loc == null || loc.isEmpty()) throw new IOException("Redirect without Location");
                    current = new URL(new URL(current), loc).toString();
                    conn.disconnect();
                    continue;
                }
                if (code < 200 || code >= 300) {
                    throw new IOException("Download failed: HTTP " + code);
                }

                long total = conn.getContentLengthLong();
                if (total > MAX_BYTES) throw new IOException("APK too large");
                File parent = dest.getParentFile();
                if (parent != null && !parent.exists() && !parent.mkdirs()) {
                    throw new IOException("Cannot create update directory");
                }
                File tmp = new File(dest.getPath() + ".tmp");
                long downloaded = 0;
                int lastPct = -1;
                try (InputStream is = conn.getInputStream(); OutputStream os = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = is.read(buf)) > 0) {
                        downloaded += n;
                        if (downloaded > MAX_BYTES) throw new IOException("APK exceeds size limit");
                        os.write(buf, 0, n);
                        if (progress != null && total > 0) {
                            int pct = (int) Math.min(100, (downloaded * 100) / total);
                            if (pct != lastPct) {
                                lastPct = pct;
                                progress.onProgress(pct);
                            }
                        }
                    }
                }
                if (!hasZipMagic(tmp)) {
                    tmp.delete();
                    throw new IOException("Downloaded file is not a valid APK");
                }
                if (dest.exists() && !dest.delete()) {
                    tmp.delete();
                    throw new IOException("Cannot replace old update APK");
                }
                if (!tmp.renameTo(dest)) {
                    tmp.delete();
                    throw new IOException("Cannot finalize downloaded APK");
                }
                return;
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        throw new IOException("Too many redirects while downloading APK");
    }

    private static boolean hasZipMagic(File f) throws IOException {
        if (f.length() < 4) return false;
        byte[] sig = new byte[4];
        try (FileInputStream fis = new FileInputStream(f)) {
            if (fis.read(sig) != 4) return false;
        }
        return sig[0] == 'P' && sig[1] == 'K' && sig[2] == 3 && sig[3] == 4;
    }
}
