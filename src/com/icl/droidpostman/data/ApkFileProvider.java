package com.icl.droidpostman.data;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

/** Minimal read-only ContentProvider that exposes only APKs inside cacheDir/updates/. */
public final class ApkFileProvider extends ContentProvider {
    public static final String AUTHORITY = "com.icl.droidpostman.apkprovider";
    private static final String MIME_APK = "application/vnd.android.package-archive";

    public static File updateFile(Context ctx, String name) {
        String safe = name == null ? "update.apk" : new File(name).getName();
        if (!safe.endsWith(".apk")) safe = "update.apk";
        return new File(new File(ctx.getCacheDir(), "updates"), safe);
    }

    public static Uri uriFor(File apk) {
        return Uri.parse("content://" + AUTHORITY + "/" + Uri.encode(apk.getName()));
    }

    private File resolveSafe(Uri uri) throws FileNotFoundException {
        Context ctx = getContext();
        String seg = uri.getLastPathSegment();
        if (ctx == null || seg == null || !seg.endsWith(".apk")) {
            throw new FileNotFoundException("Invalid APK URI");
        }
        try {
            File dir = new File(ctx.getCacheDir(), "updates").getCanonicalFile();
            File target = new File(dir, seg).getCanonicalFile();
            if (!dir.equals(target.getParentFile()) || !target.isFile()) {
                throw new FileNotFoundException("APK not found");
            }
            return target;
        } catch (IOException e) {
            throw new FileNotFoundException("Cannot resolve APK path");
        }
    }

    @Override public boolean onCreate() {
        return true;
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) throw new SecurityException("Read-only provider");
        return ParcelFileDescriptor.open(resolveSafe(uri), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public String getType(Uri uri) {
        return MIME_APK;
    }

    @Override public Cursor query(Uri uri, String[] projection, String sel, String[] selArgs, String sort) {
        try {
            File f = resolveSafe(uri);
            String[] cols = projection != null ? projection
                    : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
            MatrixCursor c = new MatrixCursor(cols, 1);
            Object[] row = new Object[cols.length];
            for (int i = 0; i < cols.length; i++) {
                if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) row[i] = f.getName();
                else if (OpenableColumns.SIZE.equals(cols[i])) row[i] = f.length();
            }
            c.addRow(row);
            return c;
        } catch (FileNotFoundException e) {
            return null;
        }
    }

    @Override public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("Read-only");
    }

    @Override public int delete(Uri uri, String sel, String[] selArgs) {
        throw new UnsupportedOperationException("Read-only");
    }

    @Override public int update(Uri uri, ContentValues values, String sel, String[] selArgs) {
        throw new UnsupportedOperationException("Read-only");
    }
}
