package com.icl.droidpostman.domain.usecase;

import com.icl.droidpostman.domain.model.ApiResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Evaluates lightweight response assertions (one rule per line):
 * - status == 200  (supports ==, !=, <, <=, >, >=)
 * - time < 1000
 * - body contains hello
 * - json $.data.items[0].name == igoy  (supports exists, ==, !=, contains)
 */
public final class AssertionEvaluator {
    public static final class Result {
        public final String rule;
        public final boolean passed;
        public final String detail;

        public Result(String rule, boolean passed, String detail) {
            this.rule = rule;
            this.passed = passed;
            this.detail = detail;
        }
    }

    private AssertionEvaluator() {}

    public static List<String> parseRules(String text) {
        List<String> out = new ArrayList<>();
        if (text == null || text.trim().isEmpty()) return out;
        for (String raw : text.split("\\r?\\n")) {
            String line = raw.trim();
            if (!line.isEmpty() && !line.startsWith("#")) out.add(line);
        }
        return out;
    }

    public static List<Result> evaluate(ApiResponse res, String rulesText) {
        List<String> rules = parseRules(rulesText);
        List<Result> out = new ArrayList<>();
        for (String rule : rules) out.add(evalOne(res, rule));
        return out;
    }

    /** Extracts a scalar value at a JSON path (e.g. "$.access_token"), or null if missing/invalid. */
    public static String extractJsonValue(String body, String path) {
        if (body == null || body.trim().isEmpty()) return null;
        try {
            Object root = new MiniJson(body).parse();
            Lookup found = lookupPath(root, path);
            if (!found.exists || found.value == null) return null;
            return String.valueOf(found.value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static Result evalOne(ApiResponse res, String rule) {
        if (res.isError()) return new Result(rule, false, "Request error: " + res.error);
        String lower = rule.toLowerCase(Locale.US);
        if (lower.startsWith("status")) return evalNumber(rule, res.code, rule.substring(6).trim(), "status");
        if (lower.startsWith("time")) return evalNumber(rule, res.timeMs, rule.substring(4).trim(), "time");
        if (lower.startsWith("body")) {
            String rest = rule.substring(4).trim();
            if (rest.toLowerCase(Locale.US).startsWith("contains ")) {
                String expected = stripQuotes(rest.substring(9).trim());
                boolean ok = res.body != null && res.body.contains(expected);
                return new Result(rule, ok, ok ? "matched" : "body missing \"" + expected + "\"");
            }
            return new Result(rule, false, "Unsupported body rule");
        }
        if (lower.startsWith("json ")) return evalJson(res, rule, rule.substring(5).trim());
        return new Result(rule, false, "Unknown assertion syntax");
    }

    private static Result evalNumber(String rule, long actual, String rest, String label) {
        String[] ops = {"==", "!=", "<=", ">=", "<", ">"};
        for (String op : ops) {
            if (rest.startsWith(op)) {
                try {
                    long expected = Long.parseLong(rest.substring(op.length()).trim());
                    boolean ok = compareNum(actual, op, expected);
                    return new Result(rule, ok, label + "=" + actual + " (expected " + op + " " + expected + ")");
                } catch (NumberFormatException e) {
                    return new Result(rule, false, "Invalid number");
                }
            }
        }
        try {
            long expected = Long.parseLong(rest);
            boolean ok = actual == expected;
            return new Result(rule, ok, label + "=" + actual + " (expected " + expected + ")");
        } catch (NumberFormatException e) {
            return new Result(rule, false, "Invalid " + label + " rule");
        }
    }

    private static boolean compareNum(long a, String op, long b) {
        switch (op) {
            case "==": return a == b;
            case "!=": return a != b;
            case "<": return a < b;
            case "<=": return a <= b;
            case ">": return a > b;
            case ">=": return a >= b;
            default: return false;
        }
    }

    private static Result evalJson(ApiResponse res, String rule, String expr) {
        int space = expr.indexOf(' ');
        if (space <= 0) return new Result(rule, false, "Missing operator");
        String path = expr.substring(0, space).trim();
        String rest = expr.substring(space + 1).trim();

        Object root;
        try {
            root = new MiniJson(res.body == null ? "" : res.body).parse();
        } catch (IllegalArgumentException e) {
            return new Result(rule, false, "Invalid JSON body");
        }
        Lookup found = lookupPath(root, path);
        if (rest.equalsIgnoreCase("exists")) {
            return new Result(rule, found.exists, found.exists ? "exists" : path + " not found");
        }
        String[] ops = {"==", "!=", "contains"};
        for (String op : ops) {
            if (rest.regionMatches(true, 0, op + " ", 0, op.length() + 1)) {
                String expected = stripQuotes(rest.substring(op.length()).trim());
                if (!found.exists) return new Result(rule, false, path + " not found");
                String actualStr = found.value == null ? "null" : String.valueOf(found.value);
                boolean ok;
                if (op.equals("==")) ok = actualStr.equals(expected);
                else if (op.equals("!=")) ok = !actualStr.equals(expected);
                else ok = actualStr.contains(expected);
                return new Result(rule, ok, actualStr + " (" + op + " " + expected + ")");
            }
        }
        return new Result(rule, false, "Unsupported JSON operator");
    }

    private static String stripQuotes(String s) {
        if (s.length() >= 2 && ((s.startsWith("\"") && s.endsWith("\"")) || (s.startsWith("'") && s.endsWith("'")))) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }

    private static final class Lookup {
        final boolean exists;
        final Object value;

        Lookup(boolean exists, Object value) {
            this.exists = exists;
            this.value = value;
        }
    }

    private static Lookup lookupPath(Object root, String path) {
        String p = path.trim();
        if (p.equals("$")) return new Lookup(true, root);
        if (p.startsWith("$.")) p = p.substring(2);
        else if (p.startsWith("$")) p = p.substring(1);

        Object cur = root;
        int i = 0;
        while (i < p.length()) {
            if (p.charAt(i) == '.') {
                i++;
                continue;
            }
            if (p.charAt(i) == '[') {
                int close = p.indexOf(']', i);
                if (close < 0) return new Lookup(false, null);
                String idxStr = p.substring(i + 1, close).trim();
                int idx;
                try {
                    idx = Integer.parseInt(idxStr);
                } catch (NumberFormatException e) {
                    return new Lookup(false, null);
                }
                if (!(cur instanceof List)) return new Lookup(false, null);
                List<?> list = (List<?>) cur;
                if (idx < 0 || idx >= list.size()) return new Lookup(false, null);
                cur = list.get(idx);
                i = close + 1;
            } else {
                int start = i;
                while (i < p.length() && p.charAt(i) != '.' && p.charAt(i) != '[') i++;
                String key = p.substring(start, i);
                if (!(cur instanceof Map)) return new Lookup(false, null);
                Map<?, ?> map = (Map<?, ?>) cur;
                if (!map.containsKey(key)) return new Lookup(false, null);
                cur = map.get(key);
            }
        }
        return new Lookup(true, cur);
    }

    /** Tiny strict recursive-descent JSON parser so domain/ stays free of org.json. */
    private static final class MiniJson {
        private final String s;
        private int i;

        MiniJson(String s) {
            this.s = s;
        }

        Object parse() {
            skipWs();
            Object v = readValue();
            skipWs();
            if (i != s.length()) throw new IllegalArgumentException("Trailing content");
            return v;
        }

        private Object readValue() {
            skipWs();
            if (i >= s.length()) throw new IllegalArgumentException("Unexpected end");
            char c = s.charAt(i);
            if (c == '{') return readObject();
            if (c == '[') return readArray();
            if (c == '"') return readString();
            if (c == 't' && s.startsWith("true", i)) { i += 4; return Boolean.TRUE; }
            if (c == 'f' && s.startsWith("false", i)) { i += 5; return Boolean.FALSE; }
            if (c == 'n' && s.startsWith("null", i)) { i += 4; return null; }
            return readNumber();
        }

        private Map<String, Object> readObject() {
            Map<String, Object> map = new LinkedHashMap<>();
            i++; // '{'
            skipWs();
            if (i < s.length() && s.charAt(i) == '}') { i++; return map; }
            while (true) {
                skipWs();
                if (i >= s.length() || s.charAt(i) != '"') throw new IllegalArgumentException("Expected key");
                String key = readString();
                skipWs();
                if (i >= s.length() || s.charAt(i) != ':') throw new IllegalArgumentException("Expected ':'");
                i++;
                map.put(key, readValue());
                skipWs();
                if (i >= s.length()) throw new IllegalArgumentException("Unterminated object");
                char sep = s.charAt(i++);
                if (sep == '}') return map;
                if (sep != ',') throw new IllegalArgumentException("Expected ','");
            }
        }

        private List<Object> readArray() {
            List<Object> list = new ArrayList<>();
            i++; // '['
            skipWs();
            if (i < s.length() && s.charAt(i) == ']') { i++; return list; }
            while (true) {
                list.add(readValue());
                skipWs();
                if (i >= s.length()) throw new IllegalArgumentException("Unterminated array");
                char sep = s.charAt(i++);
                if (sep == ']') return list;
                if (sep != ',') throw new IllegalArgumentException("Expected ','");
            }
        }

        private String readString() {
            i++; // '"'
            StringBuilder sb = new StringBuilder();
            while (i < s.length()) {
                char c = s.charAt(i++);
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    if (i >= s.length()) throw new IllegalArgumentException("Bad escape");
                    char e = s.charAt(i++);
                    switch (e) {
                        case '"': case '\\': case '/': sb.append(e); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u':
                            if (i + 4 > s.length()) throw new IllegalArgumentException("Bad unicode");
                            sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                            i += 4;
                            break;
                        default: throw new IllegalArgumentException("Unknown escape");
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Unterminated string");
        }

        private String readNumber() {
            int start = i;
            if (s.charAt(i) == '-') i++;
            while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
            if (i < s.length() && s.charAt(i) == '.') {
                i++;
                while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
            }
            if (i < s.length() && (s.charAt(i) == 'e' || s.charAt(i) == 'E')) {
                i++;
                if (i < s.length() && (s.charAt(i) == '+' || s.charAt(i) == '-')) i++;
                while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
            }
            if (i == start) throw new IllegalArgumentException("Expected number");
            return s.substring(start, i);
        }

        private void skipWs() {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
        }
    }
}
