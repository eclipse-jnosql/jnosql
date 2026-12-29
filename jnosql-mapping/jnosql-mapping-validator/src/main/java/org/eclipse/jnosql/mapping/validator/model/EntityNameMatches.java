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
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.stream.Stream;

/**
 * Finds the entities a Jakarta Query entity name refers to, for template and repository queries alike. The logical name
 * is the standard one, while the semistructured runtime looks a name up by physical name first. When the two kinds of
 * match designate different entities the execution contract cannot be established, which is reported as a conflict and
 * is not the same as a name that several entities genuinely share. Within a kind of match the pools are tried in order,
 * so that a nearer pool shadows a farther one.
 * Internal implementation; not part of the supported API.
 */
public final class EntityNameMatches {

    private EntityNameMatches() {
    }

    /**
     * The outcome of a lookup.
     *
     * @param kind     how reliable the lookup is
     * @param entities the candidate entities: one when resolved, several when ambiguous or conflicting
     */
    public record Match(Kind kind, List<EntityDeclaration> entities) {

        /**
         * How reliable a lookup is.
         */
        public enum Kind {
            /** One entity can be determined reliably. */
            RESOLVED,
            /** No entity carries the name. */
            UNRESOLVED,
            /** Several entities share the name. */
            AMBIGUOUS,
            /** The logical and physical lookups designate different entities. */
            CONFLICTING
        }

        /**
         * Returns the entity when the lookup is reliable.
         *
         * @return the entity, empty unless the kind is {@link Kind#RESOLVED}
         */
        public Optional<EntityDeclaration> entity() {
            return kind == Kind.RESOLVED ? Optional.of(entities.get(0)) : Optional.empty();
        }
    }

    /**
     * Looks the name up.
     *
     * @param name  the entity name written in the query
     * @param pools the declarations to search, nearest first
     * @return the outcome of the lookup
     * @throws NullPointerException when an argument is {@code null}
     */
    public static Match find(String name, List<? extends Collection<EntityDeclaration>> pools) {
        Objects.requireNonNull(name, "name is required");
        Objects.requireNonNull(pools, "pools is required");
        List<EntityDeclaration> logical = first(name, pools, EntityNames::isLogical);
        List<EntityDeclaration> physical = first(name, pools, EntityNames::isRegisteredAs);
        if (!logical.isEmpty() && !physical.isEmpty() && !Set.copyOf(logical).equals(Set.copyOf(physical))) {
            return new Match(Match.Kind.CONFLICTING, Stream.concat(logical.stream(), physical.stream()).distinct().toList());
        }
        List<EntityDeclaration> found = logical.isEmpty() ? physical : logical;
        return switch (found.size()) {
            case 0 -> new Match(Match.Kind.UNRESOLVED, found);
            case 1 -> new Match(Match.Kind.RESOLVED, found);
            default -> new Match(Match.Kind.AMBIGUOUS, found);
        };
    }

    private static List<EntityDeclaration> first(String name, List<? extends Collection<EntityDeclaration>> pools,
                                                 BiPredicate<EntityNames, String> kind) {
        return pools.stream()
                .map(pool -> pool.stream().filter(declaration -> declaration.isEntity() && kind.test(declaration.names(), name)).toList())
                .filter(found -> !found.isEmpty()).findFirst().orElse(List.of());
    }
}
