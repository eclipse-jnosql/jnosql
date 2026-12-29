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

/**
 * The names an entity answers to. The logical name is the one a Jakarta Query statement uses, which is
 * {@code @Entity(name)} and defaults to the Java simple class name. The physical name is the database structure,
 * which is {@code @Entity(value)} and defaults to the Java simple class name. The runtime also finds an entity by its
 * physical name, ignoring case, except for a subclass of an {@code @Inheritance} root that is not a root itself.
 * Internal implementation; not part of the supported API.
 *
 * @param logical              the name used in Jakarta Query
 * @param physical             the database structure name
 * @param lookupByPhysicalName whether the runtime registers the entity under its physical name
 */
public record EntityNames(String logical, String physical, boolean lookupByPhysicalName) {

    /**
     * Creates the names.
     *
     * @throws NullPointerException when a name is {@code null}
     */
    public EntityNames {
        Objects.requireNonNull(logical, "logical is required");
        Objects.requireNonNull(physical, "physical is required");
    }

    /**
     * Creates the names of an entity declared without explicit names.
     *
     * @param simpleName the Java simple class name
     * @return the names
     * @throws NullPointerException when {@code simpleName} is {@code null}
     */
    public static EntityNames byDefault(String simpleName) {
        return new EntityNames(simpleName, simpleName, true);
    }

    /**
     * Indicates whether a Jakarta Query entity name refers to the entity through its logical name.
     *
     * @param name the name written in the query
     * @return {@code true} when it equals the logical name
     */
    public boolean isLogical(String name) {
        return logical.equals(name);
    }

    /**
     * Indicates whether a Jakarta Query entity name refers to the entity through the physical name that the runtime
     * lookup accepts.
     *
     * @param name the name written in the query
     * @return {@code true} when the runtime finds the entity under that name
     */
    public boolean isRegisteredAs(String name) {
        return lookupByPhysicalName && physical.equalsIgnoreCase(name);
    }
}
