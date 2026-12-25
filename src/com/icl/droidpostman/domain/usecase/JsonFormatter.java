package com.icl.droidpostman.domain.usecase;

/**
 * Pretty-prints JSON text without parsing it into objects, so numbers, key order,
 * unicode and escaped slashes stay exactly as the server sent them.
 */
public final class JsonFormatter {
    private static final String INDENT = "  ";

    private JsonFormatter() {}

    /** Returns formatted JSON, or null when the text is not a well-formed object or array. */
    public static String pretty(String text) {
        if (text == null) return null;
        String s = text.trim();
        if (s.isEmpty() || (s.charAt(0) != '{' && s.charAt(0) != '[')) return null;

        StringBuilder out = new StringBuilder(s.length() + s.length() / 4);
        StringBuilder stack = new StringBuilder();
        int depth = 0;
        boolean inString = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (inString) {
                out.append(c);
                if (c == '\\' && i + 1 < s.length()) out.append(s.charAt(++i));
                else if (c == '"') inString = false;
                else if (c == '\n') return null;
                continue;
            }
            if (Character.isWhitespace(c)) continue;
            switch (c) {
                case '"':
                    inString = true;
                    out.append(c);
                    break;
                case '{':
                case '[': {
                    char close = c == '{' ? '}' : ']';
                    int j = i + 1;
                    while (j < s.length() && Character.isWhitespace(s.charAt(j))) j++;
                    out.append(c);
                    if (j < s.length() && s.charAt(j) == close) {
                        out.append(close);
                        i = j;
                    } else {
                        stack.append(close);
                        depth++;
                        newline(out, depth);
                    }
                    break;
                }
                case '}':
                case ']':
                    if (stack.length() == 0 || stack.charAt(stack.length() - 1) != c) return null;
                    stack.setLength(stack.length() - 1);
                    depth--;
                    newline(out, depth);
                    out.append(c);
                    break;
                case ',':
                    out.append(c);
                    newline(out, depth);
                    break;
                case ':':
                    out.append(": ");
                    break;
                default:
                    out.append(c);
            }
        }
        return inString || stack.length() != 0 ? null : out.toString();
    }

    private static void newline(StringBuilder out, int depth) {
        out.append('\n');
        for (int i = 0; i < depth; i++) out.append(INDENT);
    }
}
