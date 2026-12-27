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

import java.util.List;
import java.util.Set;

/**
 * {@code QRY-002}: an annotated query whose entity is established to be missing, ambiguous, or not an entity. A query
 * that names an entity the declarations do not describe is not reported, because the entity may simply not be reachable
 * from the repository.
 */
final class QueryEntityRule extends AnnotatedQueryRule {

    static final String ID = "QRY-002";

    private static final Set<EntityResolution.Status> ESTABLISHED = Set.of(EntityResolution.Status.MISSING, EntityResolution.Status.AMBIGUOUS,
            EntityResolution.Status.INVALID, EntityResolution.Status.CONTRADICTORY);

    QueryEntityRule() {
        super(ID);
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(AnnotatedQuery query) {
        EntityResolution resolution = query.entity();
        if (!ESTABLISHED.contains(resolution.status())) {
            return List.of();
        }
        String problem = query.statement().hasEntity() ? "queries " + query.statement().entity() + ", which is ambiguous among the known entities"
                : "does not name an entity with FROM and none can be inferred (" + resolution.status().name().toLowerCase() + ")";
        return List.of(new AutomaticQueryRule.Finding(problem, "Name the entity with FROM, or return the entity from the method."));
    }
}
