/*
 *  Copyright (c) 2026 Contributors to the Eclipse Foundation
 *  All rights reserved. This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License 2.0
 *  and Apache License v2.0 which accompanies this distribution.
 *  The Eclipse Public License is available at https://www.eclipse.org/legal/epl-2.0
 *  and the Apache License v2.0 is available at https://www.apache.org/licenses/LICENSE-2.0.
 *  You may elect to redistribute this code under either of these licenses.
 *  Contributors:
 *  Otavio Santana
 */
package org.eclipse.jnosql.communication.function;


/**
 * The matching of a {@code LIKE} pattern with an escape character, see {@link ScalarOperation#LIKE}.
 */
final class LikePattern {

    private static final int ONE = -1;
    private static final int MANY = -2;

    private LikePattern() {
    }

    static void requireEscape(String escape) {
        if (escape.codePointCount(0, escape.length()) != 1) {
            throw new IllegalArgumentException("The LIKE escape must be a single character but was '" + escape + "'");
        }
        if ("_".equals(escape) || "%".equals(escape)) {
            throw new IllegalArgumentException("The LIKE escape must not be a wildcard: '" + escape + "'");
        }
    }

    static boolean matches(String value, String pattern, String escape) {
        requireEscape(escape);
        int[] tokens = tokenize(pattern, escape.codePointAt(0));
        int[] text = value.codePoints().toArray();
        int t = 0;
        int p = 0;
        int star = -1;
        int resume = 0;
        // greedy matching that remembers only the last '%', so the work is bounded by |text| * |pattern|
        while (t < text.length) {
            if (p < tokens.length && tokens[p] == MANY) {
                star = p++;
                resume = t;
            } else if (p < tokens.length && (tokens[p] == ONE || tokens[p] == text[t])) {
                p++;
                t++;
            } else if (star >= 0) {
                p = star + 1;
                t = ++resume;
            } else {
                return false;
            }
        }
        while (p < tokens.length && tokens[p] == MANY) {
            p++;
        }
        return p == tokens.length;
    }

    // wildcards are encoded below zero so they never collide with a literal code point
    private static int[] tokenize(String pattern, int escape) {
        var tokens = new java.util.ArrayList<Integer>();
        int index = 0;
        while (index < pattern.length()) {
            int current = pattern.codePointAt(index);
            index += Character.charCount(current);
            if (current == escape) {
                if (index >= pattern.length()) {
                    throw new IllegalArgumentException("The LIKE pattern '" + pattern
                            + "' ends with the escape character");
                }
                int escaped = pattern.codePointAt(index);
                index += Character.charCount(escaped);
                if (escaped != '_' && escaped != '%' && escaped != escape) {
                    throw new IllegalArgumentException("The LIKE pattern '" + pattern
                            + "' escapes a character that is neither a wildcard nor the escape");
                }
                tokens.add(escaped);
            } else if (current == '_') {
                tokens.add(ONE);
            } else if (current == '%') {
                tokens.add(MANY);
            } else {
                tokens.add(current);
            }
        }
        return tokens.stream().mapToInt(Integer::intValue).toArray();
    }
}
