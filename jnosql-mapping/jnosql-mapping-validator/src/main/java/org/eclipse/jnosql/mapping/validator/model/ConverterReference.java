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
 * The converter an attribute declares explicitly, with the compatibility between the attribute type and the
 * converter entity-side type already resolved from the compiler type information.
 * Internal implementation; not part of the supported API.
 *
 * @param qualifiedName the converter qualified name
 * @param simpleName    the converter simple name
 * @param entityType    the converter entity-side type, after generic substitution
 * @param compatibility how the attribute type relates to {@code entityType}
 */
public record ConverterReference(String qualifiedName, String simpleName, TypeDescriptor entityType,
                                 Compatibility compatibility) {

    /**
     * Creates the reference.
     *
     * @throws NullPointerException when an argument is {@code null}
     */
    public ConverterReference {
        Objects.requireNonNull(qualifiedName, "qualifiedName is required");
        Objects.requireNonNull(simpleName, "simpleName is required");
        Objects.requireNonNull(entityType, "entityType is required");
        Objects.requireNonNull(compatibility, "compatibility is required");
    }
}
