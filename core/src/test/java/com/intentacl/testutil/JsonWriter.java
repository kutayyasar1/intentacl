package com.intentacl.testutil;

import java.util.List;
import java.util.Map;

/**
 * Testler için küçük JSON yazıcı. {@link TestJson#parse} ile okunan biçimin (Map, List, String,
 * Number, Boolean, null) tersini üretir.
 *
 * <p>Okunurluk için, değerlerinin hepsi basit (metin, sayı, mantıksal, null) olan nesneler tek
 * satıra yazılır; böylece test vakası dosyalarında her kural bir satırda durur.
 */
public final class JsonWriter {

    private static final String INDENT = "  ";

    private JsonWriter() {
    }

    public static String write(Object value) {
        StringBuilder sb = new StringBuilder();
        write(value, sb, 0);
        return sb.append('\n').toString();
    }

    private static void write(Object value, StringBuilder sb, int depth) {
        if (value instanceof Map<?, ?> map) {
            writeObject(map, sb, depth);
        } else if (value instanceof List<?> list) {
            writeArray(list, sb, depth);
        } else {
            writeScalar(value, sb);
        }
    }

    private static void writeObject(Map<?, ?> map, StringBuilder sb, int depth) {
        if (map.isEmpty()) {
            sb.append("{}");
            return;
        }
        boolean inline = map.values().stream().allMatch(JsonWriter::isScalar);
        sb.append('{');
        boolean first = true;
        for (Map.Entry<?, ?> e : map.entrySet()) {
            if (!first) {
                sb.append(inline ? ", " : ",");
            }
            if (!inline) {
                newline(sb, depth + 1);
            }
            first = false;
            writeScalar(String.valueOf(e.getKey()), sb);
            sb.append(": ");
            write(e.getValue(), sb, depth + 1);
        }
        if (!inline) {
            newline(sb, depth);
        }
        sb.append('}');
    }

    private static void writeArray(List<?> list, StringBuilder sb, int depth) {
        if (list.isEmpty()) {
            sb.append("[]");
            return;
        }
        sb.append('[');
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            newline(sb, depth + 1);
            write(list.get(i), sb, depth + 1);
        }
        newline(sb, depth);
        sb.append(']');
    }

    private static boolean isScalar(Object v) {
        return !(v instanceof Map<?, ?>) && !(v instanceof List<?>);
    }

    private static void writeScalar(Object v, StringBuilder sb) {
        if (v == null) {
            sb.append("null");
        } else if (v instanceof Number || v instanceof Boolean) {
            sb.append(v);
        } else {
            sb.append('"');
            for (char c : v.toString().toCharArray()) {
                switch (c) {
                    case '"' -> sb.append("\\\"");
                    case '\\' -> sb.append("\\\\");
                    case '\n' -> sb.append("\\n");
                    case '\r' -> sb.append("\\r");
                    case '\t' -> sb.append("\\t");
                    default -> {
                        if (c < 0x20) {
                            sb.append(String.format("\\u%04x", (int) c));
                        } else {
                            sb.append(c);
                        }
                    }
                }
            }
            sb.append('"');
        }
    }

    private static void newline(StringBuilder sb, int depth) {
        sb.append('\n').append(INDENT.repeat(depth));
    }
}
