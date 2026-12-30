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
 * The name the runtime registers an entity under. It is {@code @Entity(value)} and defaults to the Java simple class
 * name. The runtime finds an entity by that name, ignoring case, except for a subclass of an {@code @Inheritance} root
 * that is not a root itself.
 * Internal implementation; not part of the supported API.
 *
 * @param physical             the name the entity is registered under
 * @param lookupByPhysicalName whether the runtime registers the entity under that name
 */
public record EntityNames(String physical, boolean lookupByPhysicalName) {

    /**
     * Creates the names.
     *
     * @throws NullPointerException when the name is {@code null}
     */
    public EntityNames {
        Objects.requireNonNull(physical, "physical is required");
    }

    /**
     * Creates the names of an entity declared without an explicit name.
     *
     * @param simpleName the Java simple class name
     * @return the names
     * @throws NullPointerException when {@code simpleName} is {@code null}
     */
    public static EntityNames byDefault(String simpleName) {
        return new EntityNames(simpleName, true);
    }

    /**
     * Indicates whether a query entity name refers to the entity through the name that the runtime lookup accepts.
     *
     * @param name the name written in the query
     * @return {@code true} when the runtime finds the entity under that name
     */
    public boolean isRegisteredAs(String name) {
        return lookupByPhysicalName && physical.equalsIgnoreCase(name);
    }
}
