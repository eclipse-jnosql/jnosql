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
 * A condition of a query on one persistent attribute, free of any query syntax. Automatic repository queries, query by
 * method name, annotated queries and template queries can all be reduced to it. Internal implementation; not part of
 * the supported API.
 *
 * @param attribute the name the query uses for the attribute
 * @param operation the operation applied to the attribute
 * @param operands  the operands, as many as the operation takes
 */
public record QueryCondition(String attribute, QueryOperation operation, List<QueryOperand> operands) {

    /**
     * Creates the condition.
     *
     * @throws NullPointerException     when an argument is {@code null}
     * @throws IllegalArgumentException when the number of operands is not the one the operation takes
     */
    public QueryCondition {
        Objects.requireNonNull(attribute, "attribute is required");
        Objects.requireNonNull(operation, "operation is required");
        operands = List.copyOf(Objects.requireNonNull(operands, "operands is required"));
        if (operands.size() != operation.operands()) {
            throw new IllegalArgumentException(operation + " takes " + operation.operands() + " operand(s), but " + operands.size()
                    + " were given");
        }
    }

    /**
     * Creates a condition.
     *
     * @param attribute the name the query uses for the attribute
     * @param operation the operation
     * @param operands  the operands
     * @return the condition
     */
    public static QueryCondition of(String attribute, QueryOperation operation, QueryOperand... operands) {
        return new QueryCondition(attribute, operation, List.of(operands));
    }
}
