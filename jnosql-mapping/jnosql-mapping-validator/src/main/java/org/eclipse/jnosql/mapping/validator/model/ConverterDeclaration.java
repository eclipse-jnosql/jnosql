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
 * A converter class reduced to what the converter rules need. Internal implementation; not part of the supported API.
 *
 * @param qualifiedName    the qualified name
 * @param simpleName       the simple name
 * @param implementsContract whether the class implements {@code jakarta.nosql.AttributeConverter}
 * @param entityType       the effective entity-side type after generic substitution, unresolved when unknown
 * @param databaseType     the effective database-side type after generic substitution, unresolved when unknown
 * @param autoApply        whether the class is declared with {@code @Converter(autoApply = true)}
 * @param innerClass       whether the class is a non-static member class
 * @param enumType         whether the class is an enum
 */
public record ConverterDeclaration(String qualifiedName, String simpleName, boolean implementsContract,
                                   TypeDescriptor entityType, TypeDescriptor databaseType, boolean autoApply,
                                   boolean innerClass, boolean enumType) {

    /**
     * Creates the declaration.
     *
     * @throws NullPointerException when an argument is {@code null}
     */
    public ConverterDeclaration {
        Objects.requireNonNull(qualifiedName, "qualifiedName is required");
        Objects.requireNonNull(simpleName, "simpleName is required");
        Objects.requireNonNull(entityType, "entityType is required");
        Objects.requireNonNull(databaseType, "databaseType is required");
    }
}
