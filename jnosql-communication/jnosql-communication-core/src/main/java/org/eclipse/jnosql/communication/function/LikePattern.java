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

import java.util.regex.Pattern;

/**
 * The matching of a {@code LIKE} pattern with an escape character, see {@link ScalarOperation#LIKE}.
 */
final class LikePattern {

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
        return Pattern.compile(toRegex(pattern, escape.codePointAt(0)), Pattern.DOTALL).matcher(value).matches();
    }

    private static String toRegex(String pattern, int escape) {
        StringBuilder regex = new StringBuilder();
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
                regex.append(literal(escaped));
            } else if (current == '_') {
                regex.append('.');
            } else if (current == '%') {
                regex.append(".*");
            } else {
                regex.append(literal(current));
            }
        }
        return regex.toString();
    }

    private static String literal(int codePoint) {
        return Pattern.quote(new String(Character.toChars(codePoint)));
    }
}
