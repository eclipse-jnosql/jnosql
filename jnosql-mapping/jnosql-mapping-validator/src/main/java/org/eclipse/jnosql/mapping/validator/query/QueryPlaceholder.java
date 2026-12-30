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
package org.eclipse.jnosql.mapping.validator.query;

import java.util.Objects;
import java.util.Optional;

/**
 * A parameter placeholder of a query: a named one such as {@code :name}, or a positional one such as {@code ?1}.
 * Occurrences of the same placeholder are equal, so they share one binding. Internal implementation; not part of the
 * supported API.
 *
 * @param name     the name of a named placeholder, or an empty string for a positional one
 * @param position the position of a positional placeholder, or zero for a named one
 */
public record QueryPlaceholder(String name, int position) {

    /**
     * Creates the placeholder.
     *
     * @throws NullPointerException when {@code name} is {@code null}
     */
    public QueryPlaceholder {
        Objects.requireNonNull(name, "name is required");
    }

    /**
     * Creates a named placeholder.
     *
     * @param name the name, without the colon
     * @return the placeholder
     */
    public static QueryPlaceholder named(String name) {
        return new QueryPlaceholder(name, 0);
    }

    /**
     * Creates a positional placeholder.
     *
     * @param position the position, as written after the question mark
     * @return the placeholder
     */
    public static QueryPlaceholder positional(int position) {
        return new QueryPlaceholder("", position);
    }

    /**
     * Reads a placeholder as it is written in a query.
     *
     * @param token the text, such as {@code :name} or {@code ?1}
     * @return the placeholder, or empty when the text is not a placeholder
     * @throws NullPointerException when {@code token} is {@code null}
     */
    public static Optional<QueryPlaceholder> parse(String token) {
        Objects.requireNonNull(token, "token is required");
        if (token.length() > 1 && token.charAt(0) == ':') {
            return Optional.of(named(token.substring(1)));
        }
        if (token.length() > 1 && token.charAt(0) == '?') {
            try {
                return Optional.of(positional(Integer.parseInt(token.substring(1))));
            } catch (NumberFormatException exception) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    /**
     * Returns whether the placeholder is positional.
     *
     * @return {@code true} for {@code ?1}, {@code false} for {@code :name}
     */
    public boolean isPositional() {
        return name.isEmpty();
    }

    /**
     * Returns the placeholder as it is written in a query.
     *
     * @return the text
     */
    public String token() {
        return isPositional() ? "?" + position : ":" + name;
    }
}
