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
 * The inheritance facts of one declared type: where it sits in a hierarchy and the discriminator configuration it
 * declares itself. Defaults are not applied here, so the rules can tell an explicit declaration from a default.
 * Internal implementation; not part of the supported API.
 *
 * @param qualifiedName       the fully qualified type name, the stable subject of the violations
 * @param simpleName          the readable type name
 * @param superclassName      the fully qualified name of the direct superclass when it is a known mapped type,
 *                            otherwise {@code null}
 * @param entity              whether the type declares the entity role
 * @param abstractType        whether the type cannot be instantiated
 * @param inheritance         whether the type declares the inheritance annotation, making it a hierarchy root
 * @param discriminatorValue  the explicit discriminator value, or {@code null} when the type declares none
 * @param discriminatorColumn the explicit discriminator column, or {@code null} when the type declares none
 */
public record InheritanceNode(String qualifiedName, String simpleName, String superclassName, boolean entity,
                              boolean abstractType, boolean inheritance, String discriminatorValue,
                              String discriminatorColumn) {

    /**
     * Creates the node.
     *
     * @throws NullPointerException when a name is {@code null}
     */
    public InheritanceNode {
        Objects.requireNonNull(qualifiedName, "qualifiedName is required");
        Objects.requireNonNull(simpleName, "simpleName is required");
    }

    /**
     * Indicates whether the type is a concrete entity, the only kind that can carry a discriminator value.
     *
     * @return {@code true} for a non-abstract entity
     */
    public boolean isConcreteEntity() {
        return entity && !abstractType;
    }
}
