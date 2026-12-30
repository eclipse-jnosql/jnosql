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
package org.eclipse.jnosql.mapping.validator.invocation;

/**
 * Finds the entity a query text names. The compiler adapter implements it, so the rules never depend on the compiler.
 * An entity that is unknown, ambiguous or not reliably visible is unresolved rather than invalid.
 * Internal implementation; not part of the supported API.
 */
@FunctionalInterface
public interface EntityLookup {

    /**
     * Finds an entity by the simple or qualified name a query uses.
     *
     * @param name the entity name
     * @return the entity, or unresolved when it cannot be reliably determined
     */
    StaticValue<EntityContext> find(String name);

    /**
     * Returns a lookup that resolves no entity.
     *
     * @return the lookup
     */
    static EntityLookup none() {
        return name -> StaticValue.unresolved();
    }
}
