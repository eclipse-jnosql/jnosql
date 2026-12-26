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
package org.eclipse.jnosql.mapping.validator.identifier;

import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;

import java.util.Objects;

/**
 * A logical identifier property of an entity, after the annotations of a field, its record component and its
 * constructor parameter have been normalized into one property.
 * Internal implementation; not part of the supported API.
 *
 * @param property the Java property name, or a positional description when a constructor parameter has no name
 * @param name     the effective mapped name of the identifier
 * @param type     the declared type of the identifier
 * @param bound    whether the identifier is declared by a field rather than only by a constructor parameter
 */
public record LogicalIdentifier(String property, String name, TypeDescriptor type, boolean bound) {

    /**
     * Creates the identifier.
     *
     * @throws NullPointerException when {@code property} or {@code type} is {@code null}
     */
    public LogicalIdentifier {
        Objects.requireNonNull(property, "property is required");
        Objects.requireNonNull(type, "type is required");
    }
}
