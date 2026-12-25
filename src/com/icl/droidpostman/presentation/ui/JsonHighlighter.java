package com.icl.droidpostman.presentation.ui;

import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;

/** Lightweight single-pass syntax highlighter using Postman Light theme JSON colors. */
public final class JsonHighlighter {
    private static final int KEY = 0xFFA31515;
    private static final int STRING = 0xFF0451A5;
    private static final int NUMBER = 0xFF098658;
    private static final int KEYWORD = 0xFF005CC5;
    private static final int PUNCT = 0xFF334155;
    private static final int MAX_HIGHLIGHT_LEN = 120_000;

    private JsonHighlighter() {}

    public static CharSequence highlight(String json) {
        if (json == null || json.isEmpty() || json.length() > MAX_HIGHLIGHT_LEN) return json;
        SpannableStringBuilder sb = new SpannableStringBuilder(json);
        int n = json.length();
        int i = 0;
        while (i < n) {
            char c = json.charAt(i);
            if (c == '"') {
                int start = i++;
                while (i < n) {
                    char ch = json.charAt(i);
                    if (ch == '\\') i += 2;
                    else if (ch == '"') {
                        i++;
                        break;
                    } else {
                        i++;
                    }
                }
                int end = Math.min(i, n);
                int j = end;
                while (j < n && Character.isWhitespace(json.charAt(j))) j++;
                boolean isKey = j < n && json.charAt(j) == ':';
                span(sb, start, end, isKey ? KEY : STRING);
            } else if (c == '-' || (c >= '0' && c <= '9')) {
                int start = i++;
                while (i < n && "0123456789.eE+-".indexOf(json.charAt(i)) >= 0) i++;
                span(sb, start, i, NUMBER);
            } else if (matchesAt(json, i, "true")) {
                span(sb, i, i + 4, KEYWORD);
                i += 4;
            } else if (matchesAt(json, i, "false")) {
                span(sb, i, i + 5, KEYWORD);
                i += 5;
            } else if (matchesAt(json, i, "null")) {
                span(sb, i, i + 4, KEYWORD);
                i += 4;
            } else if ("{}[]:,".indexOf(c) >= 0) {
                span(sb, i, i + 1, PUNCT);
                i++;
            } else {
                i++;
            }
        }
        return sb;
    }

    private static boolean matchesAt(String s, int i, String word) {
        return s.regionMatches(i, word, 0, word.length());
    }

    private static void span(SpannableStringBuilder sb, int start, int end, int color) {
        sb.setSpan(new ForegroundColorSpan(color), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }
}
