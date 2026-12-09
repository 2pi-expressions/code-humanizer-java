// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.run;

import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Writes maps, collections, strings, numbers, booleans, optionals, and nulls as compact JSON.
 */
final class JsonWriter {

    /**
     * Not instantiable: static members only.
     */
    private JsonWriter() {
        // Static methods only.
    }

    /**
     * Writes a value as JSON: maps, lists, strings, numbers, booleans, and null.
     *
     * @param value the value
     *
     * @return the JSON text
     */
    static String write(Object value) {
        StringBuilder json = new StringBuilder();
        append(json, value);
        return json.toString();
    }

    /**
     * Appends a value as JSON.
     *
     * @param json the text so far
     * @param value the value
     */
    private static void append(StringBuilder json, Object value) {
        switch (value) {
            case null -> json.append("null");
            case String text -> string(json, text);
            case Number number -> json.append(number);
            case Boolean bool -> json.append(bool);
            case Optional<?> optional -> append(json, optional.orElse(null));
            case Map<?, ?> map -> {
                json.append('{');
                boolean first = true;

                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    if (!first) {
                        json.append(',');
                    }
                    first = false;
                    string(json, String.valueOf(entry.getKey()));
                    json.append(':');
                    append(json, entry.getValue());
                }
                json.append('}');
            }
            case Collection<?> collection -> {
                json.append('[');
                boolean first = true;

                for (Object element : collection) {
                    if (!first) {
                        json.append(',');
                    }
                    first = false;
                    append(json, element);
                }
                json.append(']');
            }
            default -> string(json, value.toString());
        }
    }

    /**
     * Appends a JSON string literal.
     *
     * @param json the text so far
     * @param text the string
     */
    private static void string(StringBuilder json, String text) {
        json.append('"');

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);

            switch (c) {
                case '"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                case '\n' -> json.append("\\n");
                case '\r' -> json.append("\\r");
                case '\t' -> json.append("\\t");
                default -> {
                    if (c < 0x20) {
                        json.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        json.append(c);
                    }
                }
            }
        }
        json.append('"');
    }
}
