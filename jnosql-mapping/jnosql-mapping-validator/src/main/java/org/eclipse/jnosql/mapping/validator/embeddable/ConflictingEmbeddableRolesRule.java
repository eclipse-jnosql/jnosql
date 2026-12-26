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
package org.eclipse.jnosql.mapping.validator.embeddable;

import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;

import java.util.List;

/**
 * EMB-001: a type is either an entity or an embeddable. The mapping resolves such a type as an entity, so the
 * embeddable role would be silently ignored.
 */
final class ConflictingEmbeddableRolesRule implements ValidationRule<EntityDeclaration> {

    static final String ID = "EMB-001";

    @Override
    public List<ValidationViolation> validate(EntityDeclaration declaration) {
        if (!declaration.entity() || !declaration.embeddable()) {
            return List.of();
        }
        return List.of(ValidationViolation.of(ID, declaration.qualifiedName(),
                "Type " + declaration.simpleName() + " declares both the entity and the embeddable roles.",
                "Choose the intended mapping role."));
    }
}
