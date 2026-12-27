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

import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * The semantic checks of a parsed query against the persistent attributes of the entity it addresses, shared by every
 * place a query text can appear. They delegate attribute resolution to {@link PersistentAttributes} and type
 * compatibility to {@link QueryTypeChecker}, and judge only what the declarations establish. Internal implementation;
 * not part of the supported API.
 */
public final class QueryStatementChecks {

    private QueryStatementChecks() {
    }

    /**
     * Returns the attributes the statement refers to that the entity definitely lacks.
     *
     * @param statement  the statement
     * @param attributes the persistent attributes of the queried entity
     * @return the names as written, in order
     * @throws NullPointerException when an argument is {@code null}
     */
    public static List<String> unknownAttributes(QueryStatement statement, PersistentAttributes attributes) {
        Objects.requireNonNull(statement, "statement is required");
        Objects.requireNonNull(attributes, "attributes is required");
        return statement.attributes().stream()
                .filter(name -> attributes.resolve(name).status() == AttributeResolution.Status.UNKNOWN)
                .toList();
    }

    /**
     * Returns the type problems of the comparisons of the statement.
     *
     * @param statement  the statement
     * @param attributes the persistent attributes of the queried entity
     * @param bindings   the type bound to a parameter placeholder, or empty when it is not known
     * @return the problems, empty when the statement is valid or cannot be judged
     * @throws NullPointerException when an argument is {@code null}
     */
    public static List<QueryTypeChecker.Problem> typeProblems(QueryStatement statement, PersistentAttributes attributes,
                                                              Function<QueryPlaceholder, Optional<TypeSignature>> bindings) {
        Objects.requireNonNull(statement, "statement is required");
        Objects.requireNonNull(attributes, "attributes is required");
        Objects.requireNonNull(bindings, "bindings is required");
        return statement.comparisons().stream()
                .flatMap(comparison -> QueryTypeChecker.check(attributes.resolve(comparison.attribute()),
                        comparison.condition(attributes, bindings)).stream())
                .distinct()
                .toList();
    }

    /**
     * Returns the attribute a selection of a single attribute reads.
     *
     * @param statement  the statement
     * @param attributes the persistent attributes of the queried entity
     * @return the resolution, or empty unless exactly one attribute is selected and found
     * @throws NullPointerException when an argument is {@code null}
     */
    public static Optional<AttributeResolution> selectedAttribute(QueryStatement statement, PersistentAttributes attributes) {
        Objects.requireNonNull(statement, "statement is required");
        Objects.requireNonNull(attributes, "attributes is required");
        return Optional.of(statement.selections()).filter(selections -> selections.size() == 1)
                .map(selections -> attributes.resolve(selections.get(0))).filter(AttributeResolution::found);
    }
}
