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
package org.eclipse.jnosql.mapping.validator.attribute;

import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;

import java.util.List;

/**
 * ATR-002: an attribute may combine {@code @Id} and {@code @Column}, but not when both state a different explicit
 * name, because the identifier name then silently wins over the column name.
 */
final class ConflictingMappingAnnotationsRule implements ValidationRule<EntityDeclaration> {

    static final String ID = "ATR-002";

    @Override
    public List<ValidationViolation> validate(EntityDeclaration declaration) {
        if (!declaration.hasAttributeMapping()) {
            return List.of();
        }
        return declaration.attributes().stream()
                .filter(attribute -> attribute.id() && !attribute.idName().isBlank()
                        && !attribute.columnName().isBlank() && !attribute.idName().equals(attribute.columnName()))
                .map(attribute -> new ValidationViolation(ID, declaration.qualifiedName(), attribute.property(),
                        (declaration.isEntity() ? "Entity " : "Embeddable ") + declaration.simpleName() + " maps the property " + attribute.property()
                                + " as the identifier " + attribute.idName() + " and as the column "
                                + attribute.columnName() + ".",
                        "Keep a single persistent name for the property."))
                .toList();
    }
}
