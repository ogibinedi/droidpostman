package com.icl.droidpostman.domain.usecase;

import com.icl.droidpostman.domain.model.KeyValue;
import com.icl.droidpostman.domain.model.PreparedRequest;

public final class CurlBuilder {
    private static final String CONT = " \\\n  ";

    public String build(PreparedRequest p) {
        StringBuilder sb = new StringBuilder("curl");
        if (p.method.equals("HEAD")) sb.append(" -I");
        else if (!p.method.equals("GET")) sb.append(" -X ").append(p.method);
        sb.append(' ').append(quote(p.url));
        for (KeyValue h : p.headers) sb.append(CONT).append("-H ").append(quote(h.key + ": " + h.value));
        if (p.body != null) sb.append(CONT).append("--data-raw ").append(quote(p.body));
        if (p.multipart != null) {
            for (KeyValue part : p.multipart) {
                String v = part.isFile() ? "@" + part.value : part.value;
                sb.append(CONT).append("-F ").append(quote(part.key + "=" + v));
            }
        }
        if (p.followRedirects) sb.append(CONT).append("--location");
        return sb.toString();
    }

    static String quote(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }
}
