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
import org.eclipse.jnosql.mapping.validator.identifier.LogicalIdentifiers;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;

import java.util.List;

/**
 * EMB-003: an embeddable has no identity of its own, so it must not declare or inherit a logical identifier.
 * The identifier is resolved as for entities, so the field, record component and constructor parameter of one
 * identifier count once. The identifier rules do not validate embeddables, so no ID diagnostic duplicates it.
 */
final class EmbeddableIdentifierRule implements ValidationRule<EntityDeclaration> {

    static final String ID = "EMB-003";

    @Override
    public List<ValidationViolation> validate(EntityDeclaration declaration) {
        if (!declaration.embeddable() || declaration.entity()) {
            return List.of();
        }
        LogicalIdentifiers identifiers = LogicalIdentifiers.of(declaration);
        if (identifiers.isEmpty()) {
            return List.of();
        }
        return List.of(new ValidationViolation(ID, declaration.qualifiedName(),
                identifiers.all().getFirst().property(),
                "Embeddable " + declaration.simpleName() + " declares an identifier: "
                        + identifiers.describeProperties() + ".",
                "Remove the identifier mapping; persistent identity belongs to the owning entity."));
    }
}
