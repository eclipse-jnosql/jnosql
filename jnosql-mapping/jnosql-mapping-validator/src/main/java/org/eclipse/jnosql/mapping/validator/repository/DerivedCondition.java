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

import org.eclipse.jnosql.communication.Condition;
import org.eclipse.jnosql.communication.query.ArrayQueryValue;
import org.eclipse.jnosql.communication.query.BooleanQueryValue;
import org.eclipse.jnosql.communication.query.NullQueryValue;
import org.eclipse.jnosql.communication.query.QueryValue;
import org.eclipse.jnosql.communication.query.StringQueryValue;
import org.eclipse.jnosql.mapping.validator.query.QueryOperation;

import java.util.Optional;

/**
 * A single comparison of a derived query, read from the parsed method name: the attribute, the operator, whether the
 * comparison ignores case, and the right operand the parser produced. The operand requirements derive from that operand:
 * a parameter takes one method parameter, a range two, and a null or boolean literal none.
 *
 * @param attribute  the Java property path
 * @param operator   the parsed operator
 * @param ignoreCase whether {@code IgnoreCase} applies
 * @param operand    the parsed right operand
 */
record DerivedCondition(String attribute, Condition operator, boolean ignoreCase, QueryValue<?> operand) {

    /**
     * Returns how many method parameters the comparison consumes.
     */
    int parameters() {
        if (operand instanceof ArrayQueryValue array) {
            return array.get().length;
        }
        if (operand instanceof BooleanQueryValue || operand instanceof NullQueryValue
                || operand instanceof StringQueryValue text && text.get() == null) {
            return 0;
        }
        return 1;
    }

    boolean isNullCheck() {
        return parameters() == 0 && !(operand instanceof BooleanQueryValue);
    }

    /**
     * Returns the shared operation that gives the comparison its semantics. {@code Contains} is a text operation, which
     * the shared semantics leave undetermined for collection attributes.
     */
    Optional<QueryOperation> operation() {
        if (isNullCheck()) {
            return Optional.of(QueryOperation.NULL_CHECK);
        }
        return switch (operator) {
            case EQUALS -> Optional.of(QueryOperation.EQUALITY);
            case GREATER_THAN, GREATER_EQUALS_THAN, LESSER_THAN, LESSER_EQUALS_THAN -> Optional.of(QueryOperation.ORDERED);
            case BETWEEN -> Optional.of(QueryOperation.RANGE);
            case IN -> Optional.of(QueryOperation.MEMBERSHIP);
            case LIKE, CONTAINS, STARTS_WITH, ENDS_WITH -> Optional.of(QueryOperation.TEXT);
            default -> Optional.empty();
        };
    }
}
