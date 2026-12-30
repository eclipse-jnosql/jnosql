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

import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * What a query semantic rule validates: the conditions of one query and the persistent attributes of the entity they
 * address. It does not depend on repository declarations, annotations, query syntax, the compiler or reflection.
 * Internal implementation; not part of the supported API.
 *
 * @param subject    the validation subject, such as the repository method or the query text
 * @param attributes the persistent attributes of the queried entity
 * @param conditions the conditions of the query
 */
public record QueryTarget(String subject, PersistentAttributes attributes, List<QueryCondition> conditions) {

    /**
     * Creates the target.
     *
     * @throws NullPointerException when an argument is {@code null}
     */
    public QueryTarget {
        Objects.requireNonNull(subject, "subject is required");
        Objects.requireNonNull(attributes, "attributes is required");
        conditions = List.copyOf(Objects.requireNonNull(conditions, "conditions is required"));
    }

    /**
     * Creates the target of a query on an entity.
     *
     * @param subject    the validation subject
     * @param entity     the queried entity, or {@code null} when it could not be resolved, so every name stays unresolved
     * @param known      the known declarations, from which the embeddables are looked up
     * @param conditions the conditions of the query
     * @return the target
     */
    public static QueryTarget of(String subject, EntityDeclaration entity, Collection<EntityDeclaration> known,
                                 List<QueryCondition> conditions) {
        PersistentAttributes attributes = entity == null ? PersistentAttributes.unresolved() : PersistentAttributes.of(entity, known);
        return new QueryTarget(subject, attributes, conditions);
    }
}
