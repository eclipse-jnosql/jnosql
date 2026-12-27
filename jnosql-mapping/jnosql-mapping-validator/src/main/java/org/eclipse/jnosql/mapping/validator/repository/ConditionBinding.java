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

import org.eclipse.jnosql.mapping.validator.model.RepositoryParameter;
import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;
import org.eclipse.jnosql.mapping.validator.query.QueryCondition;
import org.eclipse.jnosql.mapping.validator.query.QueryOperand;
import org.eclipse.jnosql.mapping.validator.query.QueryOperation;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * An ordinary condition parameter of an automatic query: the attribute it names, either with {@code @By} or by its Java
 * name, and the constraint it applies, either with {@code @Is}, by being a typed constraint, or by default as equality.
 * It translates the declaration into the shared {@link QueryCondition}, so the semantics are not repeated here.
 *
 * @param parameter the declared parameter
 * @param type      the parameter type after generic substitution
 */
record ConditionBinding(RepositoryParameter parameter, TypeSignature type) {

    private static final Pattern UNAVAILABLE_NAME = Pattern.compile("arg\\d+");
    private static final TypeDescriptor COLLECTION = new TypeDescriptor("java.util.List",
            Set.of("java.util.List", "java.util.Collection", "java.lang.Iterable"));
    private static final TypeSignature TEXT = TypeSignature.of(TypeDescriptor.of("java.lang.String"));

    boolean hasBy() {
        return parameter.annotation(JakartaConstraints.BY).isPresent();
    }

    boolean identifier() {
        return by().filter(JakartaConstraints.BY_ID::equals).isPresent();
    }

    /**
     * Returns the name the condition binds to: the {@code @By} value or, without it, the Java parameter name, unless the
     * compiler did not keep it and the name is only a placeholder such as {@code arg0}.
     */
    Optional<String> name() {
        if (hasBy()) {
            return by();
        }
        String javaName = parameter.name();
        return javaName.isBlank() || UNAVAILABLE_NAME.matcher(javaName).matches() ? Optional.empty() : Optional.of(javaName);
    }

    Optional<String> is() {
        return parameter.annotation(JakartaConstraints.IS)
                .map(is -> is.value("value").map(ConditionBinding::className).orElse(JakartaConstraints.EQUAL_TO));
    }

    boolean typed() {
        return !type.isArray() && JakartaConstraints.isKnown(type.type().name());
    }

    boolean plain() {
        return !typed() && is().isEmpty();
    }

    /**
     * Returns the condition on an attribute, or nothing when the declaration cannot be expressed as one, such as an
     * unsupported constraint or a range given as a single {@code @Is} value.
     */
    Optional<QueryCondition> condition(String attribute) {
        if (typed()) {
            return JakartaConstraints.operation(type.type().name()).map(operation -> new QueryCondition(attribute, operation, typedOperands(operation)));
        }
        Optional<String> constraint = is();
        if (constraint.isEmpty()) {
            return Optional.of(QueryCondition.of(attribute, QueryOperation.EQUALITY, QueryOperand.value(type)));
        }
        return JakartaConstraints.operation(constraint.get()).filter(operation -> operation.operands() == 1)
                .map(operation -> QueryCondition.of(attribute, operation, QueryOperand.value(type)));
    }

    private List<QueryOperand> typedOperands(QueryOperation operation) {
        TypeSignature value = type.arguments().size() == 1 ? type.arguments().get(0) : TypeSignature.of(TypeDescriptor.unresolved("V"));
        return switch (operation) {
            case RANGE -> List.of(QueryOperand.value(value), QueryOperand.value(value));
            case MEMBERSHIP -> List.of(QueryOperand.value(TypeSignature.parameterized(COLLECTION, List.of(value))));
            case TEXT -> List.of(QueryOperand.value(TEXT));
            default -> List.of(QueryOperand.value(value));
        };
    }

    private Optional<String> by() {
        return parameter.annotation(JakartaConstraints.BY).flatMap(by -> by.value("value"));
    }

    private static String className(String value) {
        return value.endsWith(".class") ? value.substring(0, value.length() - ".class".length()) : value;
    }
}
