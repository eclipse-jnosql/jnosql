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
package org.eclipse.jnosql.mapping.validator.converter;

import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.model.Compatibility;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;

import java.util.List;

/**
 * CNV-002: the entity-side type of an explicit converter must be compatible with the attribute type. The
 * compatibility is resolved from compiler type information, including generic substitution and boxing, and an
 * unknown outcome is never a violation. Because an attribute is checked here and not by the attribute rules, the
 * same incompatibility is reported once.
 */
final class IncompatibleConverterInputRule implements ValidationRule<EntityDeclaration> {

    static final String ID = "CNV-002";

    @Override
    public List<ValidationViolation> validate(EntityDeclaration declaration) {
        if (!declaration.hasAttributeMapping()) {
            return List.of();
        }
        return declaration.attributes().stream()
                .filter(attribute -> attribute.converted()
                        && attribute.converter().compatibility() == Compatibility.INCOMPATIBLE)
                .map(attribute -> new ValidationViolation(ID, declaration.qualifiedName(), attribute.property(),
                        "Converter " + attribute.converter().simpleName() + " cannot convert the persistent"
                                + " attribute " + declaration.simpleName() + "." + attribute.property()
                                + " of type " + attribute.type().simpleName() + ", because it converts "
                                + attribute.converter().entityType().simpleName() + ".",
                        "Select a compatible converter."))
                .toList();
    }
}
