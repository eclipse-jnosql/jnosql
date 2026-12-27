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

import java.util.List;
import java.util.Objects;

/**
 * What the Jakarta Query parser understood of a query text, reduced to what semantic validation needs and free of
 * repositories, annotations and parser types: the kind of statement, the entity it names, every persistent attribute it
 * refers to, the comparisons of those attributes and the parameter placeholders it declares. Function names, literals
 * and aliases are never attributes. A text the parser rejected is {@linkplain #valid() invalid} and carries only the
 * syntax error. Internal implementation; not part of the supported API.
 *
 * @param kind         the kind of statement
 * @param entity       the entity the statement names, or an empty string when it does not name one
 * @param selections   the attributes selected, empty for an entity or aggregate selection
 * @param aggregate    whether the selection is an aggregate
 * @param attributes   every attribute path the statement refers to, in order and without repetition
 * @param comparisons  the comparisons of attributes, including the assignments of an update
 * @param placeholders the parameter placeholders, in order and without repetition
 * @param error        the syntax error, or an empty string when the text is valid
 */
public record QueryStatement(Kind kind, String entity, List<String> selections, boolean aggregate, List<String> attributes,
                             List<QueryComparison> comparisons, List<QueryPlaceholder> placeholders, String error) {

    /**
     * The kinds of statement.
     */
    public enum Kind {
        SELECT, UPDATE, DELETE;

        /**
         * Returns whether the statement changes data.
         *
         * @return {@code true} for an update or a delete
         */
        public boolean mutation() {
            return this != SELECT;
        }
    }

    /**
     * Creates the statement.
     *
     * @throws NullPointerException when an argument is {@code null}
     */
    public QueryStatement {
        Objects.requireNonNull(kind, "kind is required");
        Objects.requireNonNull(entity, "entity is required");
        selections = List.copyOf(Objects.requireNonNull(selections, "selections is required"));
        attributes = List.copyOf(Objects.requireNonNull(attributes, "attributes is required"));
        comparisons = List.copyOf(Objects.requireNonNull(comparisons, "comparisons is required"));
        placeholders = List.copyOf(Objects.requireNonNull(placeholders, "placeholders is required"));
        Objects.requireNonNull(error, "error is required");
    }

    /**
     * Creates the statement of a text the parser rejected.
     *
     * @param kind  the kind of statement the text claims to be
     * @param error the syntax error
     * @return the statement
     */
    public static QueryStatement invalid(Kind kind, String error) {
        return new QueryStatement(kind, "", List.of(), false, List.of(), List.of(), List.of(), error);
    }

    /**
     * Returns whether the text is valid syntax.
     *
     * @return {@code false} when the parser rejected it
     */
    public boolean valid() {
        return error.isEmpty();
    }

    /**
     * Returns whether the statement names its entity.
     *
     * @return {@code true} when there is an explicit entity
     */
    public boolean hasEntity() {
        return !entity.isEmpty();
    }

    /**
     * Returns the named placeholders.
     *
     * @return the placeholders, in order
     */
    public List<QueryPlaceholder> named() {
        return placeholders.stream().filter(placeholder -> !placeholder.isPositional()).toList();
    }

    /**
     * Returns the positional placeholders.
     *
     * @return the placeholders, in order
     */
    public List<QueryPlaceholder> positional() {
        return placeholders.stream().filter(QueryPlaceholder::isPositional).toList();
    }

    /**
     * Returns whether the statement binds parameters both by name and by position.
     *
     * @return {@code true} when both styles are used
     */
    public boolean mixesBindingStyles() {
        return !named().isEmpty() && !positional().isEmpty();
    }
}
