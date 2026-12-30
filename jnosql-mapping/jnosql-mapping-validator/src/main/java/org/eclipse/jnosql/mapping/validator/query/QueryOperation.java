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

import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;

/**
 * The operations a query applies to a persistent attribute, with the number of operands each takes and what each
 * requires of the attribute. It carries the operator semantics only: it knows neither the query syntax that produced the
 * operation nor the operand types. Internal implementation; not part of the supported API.
 */
public enum QueryOperation {

    /** {@code attribute = operand}. */
    EQUALITY("equality", 1, false),
    /** {@code attribute <> operand}. */
    INEQUALITY("inequality", 1, false),
    /** {@code attribute > operand}, {@code >=}, {@code <} and {@code <=}; the attribute must be ordered. */
    ORDERED("ordered comparison", 1, false),
    /** {@code attribute BETWEEN lower AND upper}; the attribute must be ordered. */
    RANGE("range comparison", 2, false),
    /** {@code attribute IN collection}; the single operand is a collection or an array of values. */
    MEMBERSHIP("collection membership", 1, true),
    /** {@code LIKE}, {@code CONTAINS}, {@code STARTS WITH} and {@code ENDS WITH}; the attribute must be text. */
    TEXT("text operation", 1, false),
    /** {@code attribute IS NULL} and {@code IS NOT NULL}, which take no operand. */
    NULL_CHECK("null check", 0, false);

    private final String label;
    private final int operands;
    private final boolean collectionOperand;

    QueryOperation(String label, int operands, boolean collectionOperand) {
        this.label = label;
        this.operands = operands;
        this.collectionOperand = collectionOperand;
    }

    /**
     * Returns how many operands the operation takes.
     *
     * @return the operand count
     */
    public int operands() {
        return operands;
    }

    /**
     * Indicates whether the operand is a collection of values rather than a single value.
     *
     * @return {@code true} for collection membership
     */
    public boolean collectionOperand() {
        return collectionOperand;
    }

    /**
     * Returns a description for diagnostics.
     *
     * @return the label, such as {@code range comparison}
     */
    public String label() {
        return label;
    }

    /**
     * Decides whether an attribute of a type can take part in the operation, regardless of its operands.
     *
     * @param attribute the erased declared type of the attribute
     * @return {@link QueryCompatibility#INCOMPATIBLE} when the type is known not to support the operation
     */
    public QueryCompatibility supports(TypeDescriptor attribute) {
        if (!attribute.isResolved() || attribute.isCollectionOrMap()) {
            return QueryCompatibility.UNDETERMINED;
        }
        ValueFamily family = ValueFamily.of(attribute);
        return switch (this) {
            case ORDERED, RANGE -> orderedSupport(family);
            case TEXT -> textSupport(family);
            default -> QueryCompatibility.COMPATIBLE;
        };
    }

    private static QueryCompatibility orderedSupport(ValueFamily family) {
        if (family.ordered()) {
            return QueryCompatibility.COMPATIBLE;
        }
        return family == ValueFamily.OTHER ? QueryCompatibility.UNDETERMINED : QueryCompatibility.INCOMPATIBLE;
    }

    private static QueryCompatibility textSupport(ValueFamily family) {
        if (family == ValueFamily.TEXT) {
            return QueryCompatibility.COMPATIBLE;
        }
        return family == ValueFamily.OTHER ? QueryCompatibility.UNDETERMINED : QueryCompatibility.INCOMPATIBLE;
    }
}
