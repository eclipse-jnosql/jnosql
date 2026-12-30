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
 * A static field that carries persistence annotations. Internal implementation; not part of the supported API.
 *
 * @param property  the field name
 * @param mapped    whether the field is annotated as an identifier or a column
 * @param converted whether the field declares a converter
 */
public record StaticMember(String property, boolean mapped, boolean converted) {

    /**
     * Creates the member.
     *
     * @throws NullPointerException when {@code property} is {@code null}
     */
    public StaticMember {
        Objects.requireNonNull(property, "property is required");
    }
}
