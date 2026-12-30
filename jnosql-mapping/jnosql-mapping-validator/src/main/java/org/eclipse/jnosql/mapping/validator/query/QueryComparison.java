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

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * A comparison of a persistent attribute stated by a query text, before any type is attached to its operands. It is
 * turned into a {@link QueryCondition} once the types of the parameter placeholders are known, which a repository
 * takes from its method parameters and a template from its arguments. Internal implementation; not part of the
 * supported API.
 *
 * @param attribute the attribute path as written in the query
 * @param operation the operation applied to the attribute
 * @param terms     the operands as written, as many as the operation takes
 */
public record QueryComparison(String attribute, QueryOperation operation, List<QueryTerm> terms) {

    private static final TypeSignature UNDETERMINED = TypeSignature.of(TypeDescriptor.unresolved("operand"));
    private static final String COLLECTION = "java.util.Collection";
    private static final String ITERABLE = "java.lang.Iterable";

    /**
     * Creates the comparison.
     *
     * @throws NullPointerException     when an argument is {@code null}
     * @throws IllegalArgumentException when the number of terms is not the one the operation takes
     */
    public QueryComparison {
        Objects.requireNonNull(attribute, "attribute is required");
        Objects.requireNonNull(operation, "operation is required");
        terms = List.copyOf(Objects.requireNonNull(terms, "terms is required"));
        if (terms.size() != operation.operands()) {
            throw new IllegalArgumentException(operation + " takes " + operation.operands() + " operand(s), but " + terms.size()
                    + " were given");
        }
    }

    /**
     * Attaches types to the operands.
     * A single placeholder after {@code IN} may stand for one item or for a whole collection, so it is read as a
     * membership test only when the type bound to it is a collection or an array.
     *
     * @param attributes the persistent attributes of the queried entity, which type the operands that are attributes
     * @param bindings   the type bound to a placeholder, or empty when it is not known
     * @return the condition, whose operands are undetermined where nothing is known
     * @throws NullPointerException when an argument is {@code null}
     */
    public QueryCondition condition(PersistentAttributes attributes, Function<QueryPlaceholder, Optional<TypeSignature>> bindings) {
        Objects.requireNonNull(attributes, "attributes is required");
        Objects.requireNonNull(bindings, "bindings is required");
        List<QueryOperand> operands = terms.stream().map(term -> operand(term, attributes, bindings)).toList();
        boolean scalarItem = operation.collectionOperand() && !operands.get(0).attribute() && !isCollection(operands.get(0).type());
        return new QueryCondition(attribute, scalarItem && operands.get(0).type().isResolved() ? QueryOperation.EQUALITY : operation, operands);
    }

    private static QueryOperand operand(QueryTerm term, PersistentAttributes attributes,
                                        Function<QueryPlaceholder, Optional<TypeSignature>> bindings) {
        if (term instanceof QueryTerm.AttributeTerm attribute) {
            return QueryOperand.attribute(attributes.resolve(attribute.path()));
        }
        if (term instanceof QueryTerm.ParameterTerm parameter) {
            return QueryOperand.value(bindings.apply(parameter.placeholder()).orElse(UNDETERMINED));
        }
        return QueryOperand.value(UNDETERMINED);
    }

    private static boolean isCollection(TypeSignature type) {
        return type.isArray() || type.type().supertypes().contains(COLLECTION) || type.type().supertypes().contains(ITERABLE);
    }
}
