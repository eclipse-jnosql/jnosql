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
 * ENT-002: an entity must not also declare the {@code @MappedSuperclass} role, because a mapped superclass is
 * explicitly not an entity. Conflicts with {@code @Embeddable} are owned by the embeddable rules (EMB-001/EMB-002).
 */
final class ConflictingMappingRolesRule implements ValidationRule<EntityDeclaration> {

    static final String ID = "ENT-002";

    @Override
    public List<ValidationViolation> validate(EntityDeclaration declaration) {
        if (!declaration.hasConflictingRoles()) {
            return List.of();
        }
        return List.of(new ValidationViolation(ID, declaration.qualifiedName(), "@Entity, @MappedSuperclass",
                "Entity " + declaration.simpleName() + " is annotated with both @Entity and @MappedSuperclass,"
                        + " which are mutually exclusive mapping roles.",
                "Keep @Entity for a persistent type, or @MappedSuperclass for a type that only contributes mappings"
                        + " to the entities that extend it."));
    }
}
