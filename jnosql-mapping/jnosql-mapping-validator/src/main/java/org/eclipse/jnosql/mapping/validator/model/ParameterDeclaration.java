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
 * A mapped parameter of the persistence constructor. Internal implementation; not part of the supported API.
 *
 * @param name      the mapped name: the annotation value, or the parameter name for records; blank when the
 *                  parameter does not state which property it binds
 * @param type      the declared type
 * @param id        whether the parameter is annotated as an identifier
 * @param converted whether the parameter declares a converter
 */
public record ParameterDeclaration(String name, TypeDescriptor type, boolean id, boolean converted) {

    /**
     * Creates the parameter.
     *
     * @throws NullPointerException when {@code name} or {@code type} is {@code null}
     */
    public ParameterDeclaration {
        Objects.requireNonNull(name, "name is required");
        Objects.requireNonNull(type, "type is required");
    }

    /**
     * Indicates whether the parameter states the property it binds.
     *
     * @return {@code true} when the name is not blank
     */
    public boolean isNamed() {
        return !name.isBlank();
    }
}
