/*
 *  Copyright (c) 2026 Contributors to the Eclipse Foundation
 *   All rights reserved. This program and the accompanying materials
 *   are made available under the terms of the Eclipse Public License 2.0
 *   and Apache License v2.0 which accompanies this distribution.
 *   The Eclipse Public License is available at https://www.eclipse.org/legal/epl-2.0
 *   and the Apache License v2.0 is available at https://www.apache.org/licenses/LICENSE-2.0.
 *
 *   You may elect to redistribute this code under either of these licenses.
 *
 *   Contributors:
 *
 *   Otavio Santana
 */
package org.eclipse.jnosql.mapping.validator.repository;

import java.util.Locale;
import java.util.Set;

/**
 * Recognizes the key-value commands ({@code get}, {@code put} and {@code remove}) that a key-value database accepts in
 * {@code @Query}. They are not Jakarta Query, so the standard grammar must not judge them.
 */
final class KeyValueCommand {

    private static final Set<String> COMMANDS = Set.of("get", "put", "remove");

    private KeyValueCommand() {
    }

    static boolean isCommand(String text) {
        String trimmed = text.stripLeading();
        int end = 0;
        while (end < trimmed.length() && Character.isLetter(trimmed.charAt(end))) {
            end++;
        }
        boolean separated = end < trimmed.length() && !Character.isLetterOrDigit(trimmed.charAt(end)) && trimmed.charAt(end) != '_';
        return separated && COMMANDS.contains(trimmed.substring(0, end).toLowerCase(Locale.ROOT));
    }
}
