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

import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;
import org.eclipse.jnosql.mapping.validator.query.AttributeResolution;
import org.eclipse.jnosql.mapping.validator.query.QueryCompatibility;
import org.eclipse.jnosql.mapping.validator.query.QueryStatement;
import org.eclipse.jnosql.mapping.validator.query.QueryStatementChecks;
import org.eclipse.jnosql.mapping.validator.query.TypeCompatibility;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * {@code QRY-008}: an annotated {@code SELECT} whose result cannot be returned by the method, judged only where the
 * declarations establish it. A count must return a number, the selection of one attribute must return a compatible
 * type, and a selection of the entity must not return a plain scalar. Projections, several attributes, converted
 * attributes and unresolved types are never reported.
 */
final class QuerySelectionRule extends AnnotatedQueryRule {

    static final String ID = "QRY-008";

    private static final TypeSignature COUNT = TypeSignature.of(TypeDescriptor.of("java.lang.Long"));
    private static final Set<String> SCALARS = Set.of("java.lang.String", "java.lang.Boolean", "java.lang.Character", "java.lang.Byte",
            "java.lang.Short", "java.lang.Integer", "java.lang.Long", "java.lang.Float", "java.lang.Double", "java.math.BigInteger",
            "java.math.BigDecimal");

    QuerySelectionRule() {
        super(ID);
    }

    @Override
    boolean accepts(AnnotatedQuery query) {
        return query.statement().valid() && !query.statement().kind().mutation();
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(AnnotatedQuery query) {
        TypeSignature element = RepositoryEntities.unwrap(query.returnType());
        if (!element.isResolved() || element.isArray() && !element.primitive()) {
            return List.of();
        }
        return reason(query, element).map(reason -> new AutomaticQueryRule.Finding("returns " + query.returnType().displayName() + ", but " + reason,
                "Return a type that matches what the query selects.")).stream().toList();
    }

    private Optional<String> reason(AnnotatedQuery query, TypeSignature element) {
        QueryStatement statement = query.statement();
        if (statement.aggregate()) {
            return TypeCompatibility.scalar(COUNT.type(), element) == QueryCompatibility.INCOMPATIBLE ? Optional.of("a count is a number") : Optional.empty();
        }
        if (statement.selections().isEmpty()) {
            return SCALARS.contains(element.type().name()) || element.primitive() ? Optional.of("the query selects the entity") : Optional.empty();
        }
        return QueryStatementChecks.selectedAttribute(statement, query.attributes()).filter(attribute -> !attribute.converted())
                .filter(attribute -> incompatible(attribute, element))
                .map(attribute -> "the query selects '" + attribute.name() + "' of type " + attribute.type().simpleName());
    }

    private static boolean incompatible(AttributeResolution attribute, TypeSignature element) {
        return attribute.type() != null && TypeCompatibility.scalar(attribute.type(), element) == QueryCompatibility.INCOMPATIBLE;
    }
}
