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
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import java.util.Objects;

/**
 * Decides whether the type of an operand can be compared with the declared type of a persistent attribute.
 * <p>
 * Primitives and their wrappers are the same type, because a {@link TypeSignature} keeps the wrapper name. The numeric
 * types are compatible with each other, as are the textual ones. The temporal types are compatible with themselves, and
 * different temporal types are left undetermined because the value readers convert between several of them. Any other
 * pair of known families is incompatible: no implicit conversion between them is assumed. Types outside the families
 * are compatible only when one is a subtype of the other, and otherwise undetermined, since a converter may map them.
 * Attribute types are erased, so a collection attribute is always undetermined; the element type of a membership
 * operand comes from the generic arguments of the operand.
 * Internal implementation; not part of the supported API.
 */
public final class TypeCompatibility {

    private static final String COLLECTION = "java.util.Collection";
    private static final String OBJECT = "java.lang.Object";
    private static final String ITERABLE = "java.lang.Iterable";

    private TypeCompatibility() {
    }

    /**
     * Compares a single operand with an attribute.
     *
     * @param attribute the erased declared type of the attribute
     * @param operand   the type of the operand
     * @return the compatibility of the pair
     * @throws NullPointerException when an argument is {@code null}
     */
    public static QueryCompatibility scalar(TypeDescriptor attribute, TypeSignature operand) {
        Objects.requireNonNull(attribute, "attribute is required");
        Objects.requireNonNull(operand, "operand is required");
        if (!attribute.isResolved() || !operand.isResolved() || attribute.isCollectionOrMap() || operand.isArray()) {
            return QueryCompatibility.UNDETERMINED;
        }
        return between(attribute, operand.type());
    }

    /**
     * Compares the elements of a collection operand with an attribute.
     * A raw collection, or one whose element is unresolved, is undetermined.
     *
     * @param attribute the erased declared type of the attribute
     * @param operand   the type of the collection or array operand
     * @return {@link QueryCompatibility#INCOMPATIBLE} when the operand is known not to be a collection or array
     * @throws NullPointerException when an argument is {@code null}
     */
    public static QueryCompatibility membership(TypeDescriptor attribute, TypeSignature operand) {
        Objects.requireNonNull(attribute, "attribute is required");
        Objects.requireNonNull(operand, "operand is required");
        if (!operand.isResolved()) {
            return QueryCompatibility.UNDETERMINED;
        }
        if (operand.isArray()) {
            return scalar(attribute, new TypeSignature(operand.type(), operand.arguments(), operand.arrayDimensions() - 1,
                    operand.arrayDimensions() == 1 && operand.primitive()));
        }
        if (!operand.type().supertypes().contains(COLLECTION) && !operand.type().supertypes().contains(ITERABLE)) {
            return QueryCompatibility.INCOMPATIBLE;
        }
        return operand.arguments().size() == 1 ? scalar(attribute, operand.arguments().get(0)) : QueryCompatibility.UNDETERMINED;
    }

    private static QueryCompatibility between(TypeDescriptor attribute, TypeDescriptor operand) {
        if (attribute.name().equals(operand.name())) {
            return QueryCompatibility.COMPATIBLE;
        }
        ValueFamily left = ValueFamily.of(attribute);
        ValueFamily right = ValueFamily.of(operand);
        if (left == ValueFamily.OTHER || right == ValueFamily.OTHER) {
            return isSubtype(attribute, operand) ? QueryCompatibility.COMPATIBLE : QueryCompatibility.UNDETERMINED;
        }
        if (left != right) {
            return QueryCompatibility.INCOMPATIBLE;
        }
        return left == ValueFamily.TEMPORAL ? QueryCompatibility.UNDETERMINED : QueryCompatibility.COMPATIBLE;
    }

    private static boolean isSubtype(TypeDescriptor attribute, TypeDescriptor operand) {
        if (OBJECT.equals(attribute.name()) || OBJECT.equals(operand.name())) {
            return false;
        }
        return operand.supertypes().contains(attribute.name()) || attribute.supertypes().contains(operand.name());
    }
}
