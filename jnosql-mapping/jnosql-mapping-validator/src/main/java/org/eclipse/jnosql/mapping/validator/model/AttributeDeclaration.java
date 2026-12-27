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
 * A field effectively mapped by an entity, declared locally or inherited from a mapped superclass.
 * Internal implementation; not part of the supported API.
 *
 * @param property  the Java field name
 * @param name      the mapped name: the annotation value when present, otherwise the property
 * @param type      the declared type
 * @param id        whether the field is annotated as an identifier
 * @param idName    the explicit value of the identifier annotation, blank when absent
 * @param columnName the explicit value of the column annotation, blank when absent
 * @param converter the explicit converter, or {@code null} when the field declares none
 * @param embedding the embedded mapping, or {@code null} when the field is not an embedded attribute
 */
public record AttributeDeclaration(String property, String name, TypeDescriptor type, boolean id, String idName,
                                   String columnName, ConverterReference converter, Embedding embedding) {

    /**
     * Creates the attribute.
     *
     * @throws NullPointerException when {@code property}, {@code name} or {@code type} is {@code null}
     */
    public AttributeDeclaration {
        Objects.requireNonNull(property, "property is required");
        Objects.requireNonNull(name, "name is required");
        Objects.requireNonNull(type, "type is required");
        Objects.requireNonNull(idName, "idName is required");
        Objects.requireNonNull(columnName, "columnName is required");
    }

    /**
     * Creates an attribute that is not embedded.
     *
     * @throws NullPointerException when {@code property}, {@code name} or {@code type} is {@code null}
     */
    public AttributeDeclaration(String property, String name, TypeDescriptor type, boolean id, String idName,
                                String columnName, ConverterReference converter) {
        this(property, name, type, id, idName, columnName, converter, null);
    }

    /**
     * Indicates whether the field is an embedded attribute, whose own name is not a persistent name when it is flat.
     *
     * @return {@code true} when the type is an embeddable and no converter takes precedence
     */
    public boolean embedded() {
        return embedding != null;
    }

    /**
     * Indicates whether the field declares an explicit converter.
     *
     * @return {@code true} when a converter is declared
     */
    public boolean converted() {
        return converter != null;
    }
}
