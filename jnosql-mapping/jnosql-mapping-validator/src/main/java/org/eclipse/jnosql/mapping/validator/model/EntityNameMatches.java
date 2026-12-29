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
package org.eclipse.jnosql.mapping.validator.model;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.BiPredicate;

/**
 * Finds the entities a Jakarta Query entity name refers to, for template and repository queries alike. A logical name
 * match anywhere wins over a physical name match; within a kind of match the pools are tried in order, so that a nearer
 * pool shadows a farther one. The caller decides what several matches mean.
 * Internal implementation; not part of the supported API.
 */
public final class EntityNameMatches {

    private static final List<BiPredicate<EntityNames, String>> KINDS = List.of(EntityNames::isLogical, EntityNames::isRegisteredAs);

    private EntityNameMatches() {
    }

    /**
     * Returns the entities of the first pool that has a match, for the strongest kind of match.
     *
     * @param name  the entity name written in the query
     * @param pools the declarations to search, nearest first
     * @return the matching entities, empty when none matches
     * @throws NullPointerException when an argument is {@code null}
     */
    public static List<EntityDeclaration> find(String name, List<? extends Collection<EntityDeclaration>> pools) {
        Objects.requireNonNull(name, "name is required");
        Objects.requireNonNull(pools, "pools is required");
        for (BiPredicate<EntityNames, String> kind : KINDS) {
            for (Collection<EntityDeclaration> pool : pools) {
                List<EntityDeclaration> found = pool.stream()
                        .filter(declaration -> declaration.isEntity() && kind.test(declaration.names(), name)).toList();
                if (!found.isEmpty()) {
                    return found;
                }
            }
        }
        return List.of();
    }
}
