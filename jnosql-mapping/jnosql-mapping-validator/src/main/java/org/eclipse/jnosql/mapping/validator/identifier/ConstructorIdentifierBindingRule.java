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

import java.util.List;

/**
 * ID-004: the identifier parameter of the persistence constructor must bind the declared identifier.
 * Only an unambiguously determined constructor is inspected, because constructor selection itself belongs to the
 * constructor rules. Names are compared only when the parameter states one, and types only when neither side has
 * a converter. Entities with several identifiers are owned by ID-002.
 */
final class ConstructorIdentifierBindingRule implements ValidationRule<EntityDeclaration> {

    static final String ID = "ID-004";

    @Override
    public List<ValidationViolation> validate(EntityDeclaration declaration) {
        if (!declaration.isEntity()) {
            return List.of();
        }
        List<AttributeDeclaration> idFields = declaration.attributes().stream()
                .filter(AttributeDeclaration::id).toList();
        List<ParameterDeclaration> idParameters = declaration.constructorParameters().stream()
                .filter(ParameterDeclaration::id).toList();
        if (idFields.size() != 1 || idParameters.isEmpty() || LogicalIdentifiers.of(declaration).isAmbiguous()) {
            return List.of();
        }
        AttributeDeclaration field = idFields.getFirst();
        if (idParameters.size() > 1) {
            return List.of(violation(declaration, field, "the persistence constructor declares "
                    + idParameters.size() + " identifier parameters, so the identifier binding is ambiguous"));
        }
        ParameterDeclaration parameter = idParameters.getFirst();
        if (parameter.isNamed() && !parameter.name().equals(field.name())) {
            return List.of(violation(declaration, field, "the persistence constructor binds the identifier"
                    + " parameter " + parameter.name() + ", which refers to a different property"));
        }
        if (!compatible(field, parameter)) {
            return List.of(violation(declaration, field, "the persistence constructor binds an incompatible"
                    + " identifier parameter of type " + parameter.type().simpleName()));
        }
        return List.of();
    }

    private static ValidationViolation violation(EntityDeclaration declaration, AttributeDeclaration field,
                                                 String problem) {
        return new ValidationViolation(ID, declaration.qualifiedName(), field.property(),
                "Entity " + declaration.simpleName() + " declares an identifier of the property " + field.property()
                        + ", but " + problem + ".",
                "Align the identifier mapping and constructor parameter name and type.");
    }

    private static boolean compatible(AttributeDeclaration field, ParameterDeclaration parameter) {
        return field.converted() || parameter.converted() || field.type().isCompatibleWith(parameter.type());
    }
}
