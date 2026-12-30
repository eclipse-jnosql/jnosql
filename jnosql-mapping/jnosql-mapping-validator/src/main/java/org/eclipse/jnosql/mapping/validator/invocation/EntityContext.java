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
import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;
import org.eclipse.jnosql.mapping.validator.query.AttributeResolution;
import org.eclipse.jnosql.mapping.validator.query.AttributeResolution.Status;
import org.eclipse.jnosql.mapping.validator.query.PersistentAttributes;

import java.util.List;
import java.util.Objects;

/**
 * An entity the compiler could reliably resolve, with the persistent attributes the query rules validate against.
 * Internal implementation; not part of the supported API.
 *
 * @param entity     the entity declaration
 * @param attributes its persistent attributes, including the inherited and embedded ones
 */
public record EntityContext(EntityDeclaration entity, PersistentAttributes attributes) {

    private static final List<String> SCALAR_PACKAGES = List.of("java.lang.", "java.time.", "java.math.");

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
     * Indicates whether the name is demonstrably not a persistent attribute. A path below an attribute whose type is not
     * modeled, such as a mapped entity type, is not refuted. A path below a scalar attribute or a modeled embeddable is.
     *
     * @param name the attribute name or path
     * @return {@code true} when the name is unknown
     */
    boolean refutes(String name) {
        if (attributes.resolve(name).status() != Status.UNKNOWN) {
            return false;
        }
        int dot = name.lastIndexOf('.');
        if (dot < 0) {
            return true;
        }
        AttributeResolution parent = attributes.resolve(name.substring(0, dot));
        return switch (parent.status()) {
            case UNKNOWN -> true;
            case PROPERTY, STORAGE_NAME -> attributes.hasMembers(parent.property()) || isScalar(parent);
            case UNRESOLVED -> false;
        };
    }

    private static boolean isScalar(AttributeResolution attribute) {
        TypeDescriptor type = attribute.type();
        if (attribute.converted() || !type.isResolved() || type.isCollectionOrMap()) {
            return false;
        }
        String name = type.name();
        return !name.contains(".") || SCALAR_PACKAGES.stream().anyMatch(name::startsWith) || "java.util.UUID".equals(name);
    }
}
