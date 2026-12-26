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
package org.eclipse.jnosql.mapping.validator.entity;

import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;

import java.util.List;

/**
 * ENT-001: a concrete entity must have effective mapped attributes. The declaration already resolves the supported
 * mapping conventions and inheritance, so the effective attributes are the mapped fields plus the mapped
 * constructor parameters; unannotated Java fields are not persistent. An identifier-only entity is valid.
 * Abstract hierarchy roots, unsupported kinds (ENT-003) and role conflicts (ENT-002) are owned elsewhere.
 */
final class EntityWithoutAttributesRule implements ValidationRule<EntityDeclaration> {

    static final String ID = "ENT-001";

    @Override
    public List<ValidationViolation> validate(EntityDeclaration declaration) {
        if (!declaration.isEntity() || declaration.abstractType() || declaration.unsupportedKind()
                || declaration.hasConflictingRoles() || hasEffectiveAttributes(declaration)) {
            return List.of();
        }
        return List.of(ValidationViolation.of(ID, declaration.qualifiedName(),
                "Entity " + declaration.simpleName() + " does not declare or inherit any persistent attributes.",
                "Annotate persistent properties with supported Jakarta NoSQL mapping annotations."));
    }

    private static boolean hasEffectiveAttributes(EntityDeclaration declaration) {
        return !declaration.attributes().isEmpty() || !declaration.constructorParameters().isEmpty();
    }
}
