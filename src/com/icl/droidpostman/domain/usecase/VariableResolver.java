package com.icl.droidpostman.domain.usecase;

import com.icl.droidpostman.domain.model.ApiRequest;
import com.icl.droidpostman.domain.model.Environment;
import com.icl.droidpostman.domain.model.KeyValue;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Replaces {{name}} placeholders using the active environment. Unknown names stay untouched. */
public final class VariableResolver {
    private static final Pattern VAR = Pattern.compile("\\{\\{\\s*([^{}]+?)\\s*\\}\\}");

    public ApiRequest resolve(ApiRequest src, Environment env) {
        ApiRequest r = src.copy();
        if (env == null) return r;
        Map<String, String> vars = new HashMap<>();
        for (KeyValue kv : env.vars) if (kv.isActive()) vars.put(kv.key.trim(), kv.value);

        r.url = apply(r.url, vars);
        r.authA = apply(r.authA, vars);
        r.authB = apply(r.authB, vars);
        r.body = apply(r.body, vars);
        applyAll(r.params, vars);
        applyAll(r.headers, vars);
        applyAll(r.form, vars);
        return r;
    }

    private static void applyAll(List<KeyValue> list, Map<String, String> vars) {
        for (KeyValue kv : list) {
            kv.key = apply(kv.key, vars);
            if (!kv.isFile()) kv.value = apply(kv.value, vars);
        }
    }

    static String apply(String text, Map<String, String> vars) {
        if (text == null || text.isEmpty()) return text;
        Matcher m = VAR.matcher(text);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String v = vars.get(m.group(1));
            m.appendReplacement(sb, Matcher.quoteReplacement(v != null ? v : m.group()));
        }
        m.appendTail(sb);
        return sb.toString();
    }
}
