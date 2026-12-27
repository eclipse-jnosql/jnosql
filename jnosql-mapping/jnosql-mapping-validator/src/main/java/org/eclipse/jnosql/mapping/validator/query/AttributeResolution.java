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
package org.eclipse.jnosql.mapping.validator.query;

import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;

import java.util.Objects;

/**
 * The outcome of looking up a name used by a query among the persistent attributes of an entity.
 * Internal implementation; not part of the supported API.
 *
 * @param status       how the name was resolved
 * @param name         the name as written in the query
 * @param property     the Java property path, such as {@code address.city}, or {@code null} when it is not a property
 * @param storageName  the storage path, or {@code null} when the name did not resolve to an attribute
 * @param type         the erased declared type of the attribute, or {@code null} when the name did not resolve
 * @param identifier   whether the attribute is the effective identifier of the entity
 * @param converted    whether the attribute is converted, so its stored type may differ from its Java type
 */
public record AttributeResolution(Status status, String name, String property, String storageName, TypeDescriptor type,
                                  boolean identifier, boolean converted) {

    /**
     * Creates the resolution.
     *
     * @throws NullPointerException when {@code status} or {@code name} is {@code null}
     */
    public AttributeResolution {
        Objects.requireNonNull(status, "status is required");
        Objects.requireNonNull(name, "name is required");
    }

    static AttributeResolution of(Status status, String name) {
        return new AttributeResolution(status, name, null, null, null, false, false);
    }

    /**
     * Indicates whether the name reached a persistent attribute, by its Java property or by its storage name.
     *
     * @return {@code true} when the attribute is known
     */
    public boolean found() {
        return status == Status.PROPERTY || status == Status.STORAGE_NAME;
    }

    /**
     * How a name used by a query relates to the persistent attributes of an entity.
     */
    public enum Status {
        /** The name is a Java property path, or the {@code id} alias of the effective identifier. */
        PROPERTY,
        /** The name is not a property but matches a storage name, which the mapping passes through unchanged. */
        STORAGE_NAME,
        /** The metadata is complete and the name matches no attribute. */
        UNKNOWN,
        /** The metadata needed to decide is missing or ambiguous, so nothing can be concluded. */
        UNRESOLVED
    }
}
