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

import org.eclipse.jnosql.mapping.validator.query.QueryOperation;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The Jakarta Data constraints that the JNoSQL repository support accepts, as {@code @Is} values and as typed constraint
 * parameters, mapped to the shared query operations. The set follows the constraint conversion of the mapping core:
 * {@code Null} and {@code NotNull} are Jakarta Data constraints that it rejects. Only declared type names are
 * examined; no constraint is created or evaluated.
 */
final class JakartaConstraints {

    static final String BY = "jakarta.data.repository.By";
    static final String IS = "jakarta.data.repository.Is";
    static final String SELECT = "jakarta.data.repository.Select";
    static final String BY_ID = "id(this)";
    static final String EQUAL_TO = "jakarta.data.constraint.EqualTo";

    private static final String PACKAGE = "jakarta.data.constraint.";
    private static final Map<String, QueryOperation> OPERATIONS = Map.ofEntries(
            Map.entry(PACKAGE + "AtLeast", QueryOperation.ORDERED),
            Map.entry(PACKAGE + "AtMost", QueryOperation.ORDERED),
            Map.entry(PACKAGE + "GreaterThan", QueryOperation.ORDERED),
            Map.entry(PACKAGE + "LessThan", QueryOperation.ORDERED),
            Map.entry(PACKAGE + "Between", QueryOperation.RANGE),
            Map.entry(PACKAGE + "NotBetween", QueryOperation.RANGE),
            Map.entry(EQUAL_TO, QueryOperation.EQUALITY),
            Map.entry(PACKAGE + "NotEqualTo", QueryOperation.INEQUALITY),
            Map.entry(PACKAGE + "In", QueryOperation.MEMBERSHIP),
            Map.entry(PACKAGE + "NotIn", QueryOperation.MEMBERSHIP),
            Map.entry(PACKAGE + "Like", QueryOperation.TEXT),
            Map.entry(PACKAGE + "NotLike", QueryOperation.TEXT));
    private static final Set<String> REJECTED = Set.of(PACKAGE + "Null", PACKAGE + "NotNull");

    private JakartaConstraints() {
    }

    static Optional<QueryOperation> operation(String constraint) {
        return Optional.ofNullable(OPERATIONS.get(constraint));
    }

    static boolean isRejected(String constraint) {
        return REJECTED.contains(constraint);
    }

    static boolean isKnown(String constraint) {
        return OPERATIONS.containsKey(constraint) || REJECTED.contains(constraint);
    }
}
