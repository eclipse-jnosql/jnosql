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

import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.eclipse.jnosql.mapping.validator.query.AttributeResolution.Status;
import org.eclipse.jnosql.mapping.validator.query.PersistentAttributes;

import java.util.Objects;

/**
 * An entity the compiler could reliably resolve, with the persistent attributes the query rules validate against.
 * Internal implementation; not part of the supported API.
 *
 * @param entity     the entity declaration
 * @param attributes its persistent attributes, including the inherited and embedded ones
 */
public record EntityContext(EntityDeclaration entity, PersistentAttributes attributes) {

    /**
     * Creates the context.
     *
     * @throws NullPointerException when an argument is {@code null}
     */
    public EntityContext {
        Objects.requireNonNull(entity, "entity is required");
        Objects.requireNonNull(attributes, "attributes is required");
    }

    /**
     * Indicates whether the name is demonstrably not a persistent attribute. A path below a known attribute, such as one
     * of a mapped entity type, is not refuted because its target type is not modeled.
     *
     * @param name the attribute name or path
     * @return {@code true} when the name is unknown
     */
    boolean refutes(String name) {
        if (attributes.resolve(name).status() != Status.UNKNOWN) {
            return false;
        }
        int dot = name.indexOf('.');
        return dot < 0 || attributes.resolve(name.substring(0, dot)).status() == Status.UNKNOWN;
    }
}
