package com.icl.droidpostman.data;

import android.content.Context;
import android.net.Uri;
import com.icl.droidpostman.domain.gateway.FileSource;
import java.io.IOException;
import java.io.InputStream;

public final class AndroidFileSource implements FileSource {
    private final Context context;

    public AndroidFileSource(Context context) {
        this.context = context.getApplicationContext();
    }

    @Override public InputStream open(String uri) throws IOException {
        InputStream in = context.getContentResolver().openInputStream(Uri.parse(uri));
        if (in == null) throw new IOException("Cannot open file: " + uri);
        return in;
    }

    @Override public String mimeType(String uri) {
        String type = context.getContentResolver().getType(Uri.parse(uri));
        return type != null && !type.isEmpty() ? type : "application/octet-stream";
    }
}
