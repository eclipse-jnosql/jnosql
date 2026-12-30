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
 * Checks a query condition against the attribute it addresses: whether the operation suits the attribute type
 * ({@link QueryOperation#supports}) and whether each operand suits the attribute ({@link TypeCompatibility}).
 * A converted attribute or operand is never reported, because its stored type is not its Java type, and neither is
 * anything that cannot be determined from the declarations. It reports no unknown attributes: that is the
 * job of {@link PersistentAttributes}. Internal implementation; not part of the supported API.
 */
public final class QueryTypeChecker {

    private QueryTypeChecker() {
    }

    /**
     * Returns the semantic problems of a condition.
     *
     * @param attribute the resolution of the attribute the condition addresses
     * @param condition the condition
     * @return the problems, empty when the condition is valid or cannot be judged
     * @throws NullPointerException when an argument is {@code null}
     */
    public static List<Problem> check(AttributeResolution attribute, QueryCondition condition) {
        Objects.requireNonNull(attribute, "attribute is required");
        Objects.requireNonNull(condition, "condition is required");
        if (!attribute.found() || attribute.converted() || attribute.type() == null) {
            return List.of();
        }
        QueryOperation operation = condition.operation();
        String subject = "attribute '" + attribute.name() + "' of type " + attribute.type().simpleName();
        if (operation.supports(attribute.type()) == QueryCompatibility.INCOMPATIBLE) {
            return List.of(new Problem(subject + " does not support the " + operation.label(),
                    "Apply the " + operation.label() + " only to an attribute of a supported type."));
        }
        return condition.operands().stream()
                .filter(operand -> !operand.converted() && isIncompatible(attribute, operation, operand))
                .map(operand -> new Problem(subject + " cannot be used in a " + operation.label() + " with an operand of type "
                        + operand.type().displayName(), "Use an operand whose type matches the attribute type."))
                .toList();
    }

    private static boolean isIncompatible(AttributeResolution attribute, QueryOperation operation, QueryOperand operand) {
        QueryCompatibility compatibility = operation.collectionOperand()
                ? TypeCompatibility.membership(attribute.type(), operand.type())
                : TypeCompatibility.scalar(attribute.type(), operand.type());
        return compatibility == QueryCompatibility.INCOMPATIBLE;
    }

    /**
     * A semantic problem of a condition.
     *
     * @param description    what is wrong
     * @param recommendation the corrective action
     */
    public record Problem(String description, String recommendation) {
    }
}
