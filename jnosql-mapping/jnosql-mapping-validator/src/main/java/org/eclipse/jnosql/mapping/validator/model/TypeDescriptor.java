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

import java.util.Objects;
import java.util.Set;

/**
 * A declared Java type reduced to what the rules need: its erased name and the names of all its supertypes,
 * with primitives already replaced by their wrapper. Internal implementation; not part of the supported API.
 *
 * @param name       the erased qualified name
 * @param supertypes the erased qualified names of the type itself and of all its supertypes
 */
public record TypeDescriptor(String name, Set<String> supertypes) {

    private static final String COLLECTION = "java.util.Collection";
    private static final String MAP = "java.util.Map";

    /**
     * Creates the descriptor.
     *
     * @throws NullPointerException when an argument is {@code null}
     */
    public TypeDescriptor {
        Objects.requireNonNull(name, "name is required");
        supertypes = Set.copyOf(Objects.requireNonNull(supertypes, "supertypes is required"));
    }

    /**
     * Creates a descriptor for a type without supertypes other than itself.
     *
     * @param name the erased qualified name
     * @return the descriptor
     */
    public static TypeDescriptor of(String name) {
        return new TypeDescriptor(name, Set.of(name));
    }

    /**
     * Creates a descriptor for a type the compiler could not resolve, so rules defer instead of guessing.
     *
     * @param name the name as written in the source
     * @return the unresolved descriptor
     */
    public static TypeDescriptor unresolved(String name) {
        return new TypeDescriptor(name, Set.of());
    }

    /**
     * Indicates whether the type is known, which is the case when it has at least itself as a supertype.
     *
     * @return {@code false} for types created by {@link #unresolved(String)}
     */
    public boolean isResolved() {
        return !supertypes.isEmpty();
    }

    /**
     * Returns the unqualified name, for diagnostics.
     *
     * @return the simple name
     */
    public String simpleName() {
        return name.substring(name.lastIndexOf('.') + 1);
    }

    /**
     * Indicates whether the type is a {@code java.util.Collection} or a {@code java.util.Map}.
     *
     * @return {@code true} for collections and maps
     */
    public boolean isCollectionOrMap() {
        return supertypes.contains(COLLECTION) || supertypes.contains(MAP);
    }

    /**
     * Indicates whether either type is assignable to the other. An unresolved type is compatible with anything,
     * because an unknown fact is not a violation.
     *
     * @param other the other type
     * @return {@code true} when one is the same as, or a subtype of, the other, or when either is unresolved
     */
    public boolean isCompatibleWith(TypeDescriptor other) {
        if (!isResolved() || !other.isResolved()) {
            return true;
        }
        return supertypes.contains(other.name) || other.supertypes.contains(name);
    }
}
