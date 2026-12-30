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
package org.eclipse.jnosql.mapping.validator.repository;

import org.eclipse.jnosql.mapping.validator.model.AnnotationDeclaration;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import java.util.List;
import java.util.Map;

/**
 * Tells whether a type is a Jakarta NoSQL entity from the annotations the reader recorded for it. A type the reader
 * did not describe is unknown, never assumed to be or not to be an entity.
 */
final class EntityTypes {

    enum Kind { ENTITY, OTHER, UNKNOWN }

    private final Map<String, List<AnnotationDeclaration>> annotations;

    EntityTypes(Map<String, List<AnnotationDeclaration>> annotations) {
        this.annotations = annotations;
    }

    Kind kindOf(TypeSignature signature) {
        if (signature.primitive() || signature.isArray()) {
            return Kind.OTHER;
        }
        return signature.type().isResolved() ? kindOfName(signature.type().name()) : Kind.UNKNOWN;
    }

    Kind kindOfName(String name) {
        if (!annotations.containsKey(name)) {
            return Kind.UNKNOWN;
        }
        return AnnotationDeclaration.find(annotations.get(name), RepositoryOwnershipResolver.ENTITY).isPresent() ? Kind.ENTITY : Kind.OTHER;
    }
}
