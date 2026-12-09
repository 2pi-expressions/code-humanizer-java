// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Finds URL spans in decoded strings for classification and line breaking.
 */
final class ReflowUrls {

    private static final Pattern URL = Pattern.compile(
        "(?<![\\p{L}\\p{N}_])(?:[a-z][a-z0-9+.-]{0,31}://|www\\.|mailto:)"
        + "[^\\s\\p{Z}<>\"'`\\\\]+",

        Pattern.CASE_INSENSITIVE
    );

    private ReflowUrls() {
    }

    record Span(int start, int end) {
    }

    static List<Span> find(String value) {
        var spans = new ArrayList<Span>();
        var match = URL.matcher(value);
        while (match.find()) {
            spans.add(new Span(match.start(), end(value, match.start(), match.end())));
        }
        return spans;
    }

    static String without(String value, List<Span> spans) {
        if (spans.isEmpty()) {
            return value;
        }
        StringBuilder masked = new StringBuilder(value.length());
        int start = 0;
        for (Span span : spans) {
            masked.append(value, start, span.start()).append(' ');
            start = span.end();
        }
        return masked.append(value, start, value.length()).toString();
    }

    private static int end(String value, int start, int end) {
        // A URL can contain balanced punctuation, such as a wiki URL ending in "(software)".
        String openers = "([{";
        String closers = ")]}";
        int[] surplus = new int[closers.length()];
        for (int at = start; at < end; at++) {
            char character = value.charAt(at);
            int kind = closers.indexOf(character);
            if (kind >= 0) {
                surplus[kind]++;
            }
            kind = openers.indexOf(character);
            if (kind >= 0) {
                surplus[kind]--;
            }
        }
        while (".,!?:;)]}".indexOf(value.charAt(end - 1)) >= 0) {
            int kind = closers.indexOf(value.charAt(end - 1));
            if (kind >= 0 && surplus[kind]-- <= 0) {
                break;
            }
            end--;
        }
        return end;
    }
}
