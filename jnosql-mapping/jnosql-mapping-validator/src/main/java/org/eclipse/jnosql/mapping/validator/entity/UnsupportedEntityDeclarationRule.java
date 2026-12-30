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
 * ENT-003: an entity must be a class or a record. Interfaces, annotation types and enums can never be instantiated
 * as entities. Abstract classes, immutable classes, records and nested classes are supported and not reported;
 * kinds that cannot be established from the declaration (for example inner classes needing an enclosing instance)
 * are deliberately left to the existing mapping failures.
 */
final class UnsupportedEntityDeclarationRule implements ValidationRule<EntityDeclaration> {

    static final String ID = "ENT-003";

    @Override
    public List<ValidationViolation> validate(EntityDeclaration declaration) {
        if (!declaration.isEntity() || !declaration.unsupportedKind()) {
            return List.of();
        }
        return List.of(ValidationViolation.of(ID, declaration.qualifiedName(),
                "Entity " + declaration.simpleName() + " is declared as " + declaration.kind()
                        + ", which cannot be instantiated as an entity.",
                "Declare the entity as a class or a record, or remove @Entity from " + declaration.simpleName() + "."));
    }
}
