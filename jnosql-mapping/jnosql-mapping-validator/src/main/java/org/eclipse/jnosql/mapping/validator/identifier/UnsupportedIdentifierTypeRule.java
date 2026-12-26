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
package org.eclipse.jnosql.mapping.validator.identifier;

import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.model.AttributeDeclaration;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.eclipse.jnosql.mapping.validator.model.ParameterDeclaration;
import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;

import java.util.ArrayList;
import java.util.List;

/**
 * ID-003: an identifier must be a single value. The mapping contract defines no closed list of identifier types, so
 * only collections and maps are rejected; an identifier with a converter is accepted because the stored type is
 * the converter's. Unknown or provider-specific types are never reported.
 */
final class UnsupportedIdentifierTypeRule implements ValidationRule<EntityDeclaration> {

    static final String ID = "ID-003";

    @Override
    public List<ValidationViolation> validate(EntityDeclaration declaration) {
        if (!declaration.isEntity()) {
            return List.of();
        }
        List<ValidationViolation> violations = new ArrayList<>();
        List<AttributeDeclaration> fields = declaration.attributes().stream().filter(AttributeDeclaration::id).toList();
        if (fields.isEmpty()) {
            declaration.constructorParameters().stream().filter(ParameterDeclaration::id)
                    .filter(parameter -> !parameter.converted())
                    .filter(parameter -> parameter.type().isCollectionOrMap())
                    .forEach(parameter -> violations.add(violation(declaration,
                            parameter.isNamed() ? parameter.name() : "constructor parameter", parameter.type())));
        }
        fields.stream().filter(field -> !field.converted()).filter(field -> field.type().isCollectionOrMap())
                .forEach(field -> violations.add(violation(declaration, field.property(), field.type())));
        return violations;
    }

    private static ValidationViolation violation(EntityDeclaration declaration, String property, TypeDescriptor type) {
        return new ValidationViolation(ID, declaration.qualifiedName(), property,
                "Entity " + declaration.simpleName() + " declares the identifier " + property + " of type "
                        + type.simpleName() + ", which is not a single identity value.",
                "Use a supported scalar identifier type, or declare a converter for the identifier.");
    }
}
