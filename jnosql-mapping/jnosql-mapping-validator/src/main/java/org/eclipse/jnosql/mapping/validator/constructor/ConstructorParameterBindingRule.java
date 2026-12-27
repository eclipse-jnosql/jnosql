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
package org.eclipse.jnosql.mapping.validator.constructor;

import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.eclipse.jnosql.mapping.validator.model.AttributeDeclaration;
import org.eclipse.jnosql.mapping.validator.model.ConstructorDeclaration;
import org.eclipse.jnosql.mapping.validator.model.ParameterDeclaration;

import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * CTR-004: every mapped parameter of the selected annotated constructor must bind exactly one persistent
 * attribute by its effective name, with a compatible type, and no two parameters may bind the same name.
 * Identifier parameters are ID-004; attributes sharing a name are ATR-001; unresolved types, converted
 * parameters and converted attributes defer the type check.
 */
final class ConstructorParameterBindingRule implements ValidationRule<EntityDeclaration> {

    static final String ID = "CTR-004";

    @Override
    public List<ValidationViolation> validate(EntityDeclaration declaration) {
        if (!declaration.requiresPersistenceConstructor()) {
            return List.of();
        }
        return declaration.selectedAnnotatedConstructor().map(constructor -> validate(declaration, constructor))
                .orElse(List.of());
    }

    private static List<ValidationViolation> validate(EntityDeclaration declaration,
                                                      ConstructorDeclaration constructor) {
        List<ParameterDeclaration> parameters = constructor.mappedParameters();
        Map<String, Long> bindings = parameters.stream().filter(ParameterDeclaration::isNamed)
                .collect(Collectors.groupingBy(ParameterDeclaration::name, Collectors.counting()));
        return parameters.stream().filter(parameter -> !parameter.id())
                .flatMap(parameter -> problem(declaration, parameter, bindings).stream())
                .toList();
    }

    private static Optional<ValidationViolation> problem(EntityDeclaration declaration,
                                                                  ParameterDeclaration parameter,
                                                                  Map<String, Long> bindings) {
        if (!parameter.isNamed()) {
            return violation(declaration, parameter, "does not state the persistent name it binds");
        }
        if (bindings.get(parameter.name()) > 1) {
            return violation(declaration, parameter, "binds the persistent name " + parameter.name()
                    + " more than once");
        }
        List<AttributeDeclaration> candidates = declaration.attributes().stream()
                .filter(attribute -> attribute.name().equals(parameter.name())).toList();
        if (candidates.isEmpty()) {
            return violation(declaration, parameter, "binds the persistent name " + parameter.name()
                    + ", which no persistent attribute declares");
        }
        AttributeDeclaration attribute = candidates.getFirst();
        if (candidates.size() == 1 && !attribute.id() && !attribute.converted() && !parameter.converted()
                && !attribute.type().isCompatibleWith(parameter.type())) {
            return violation(declaration, parameter, "of type " + parameter.type().simpleName()
                    + " is incompatible with the persistent attribute " + attribute.property() + " of type "
                    + attribute.type().simpleName());
        }
        return Optional.empty();
    }

    private static Optional<ValidationViolation> violation(EntityDeclaration declaration,
                                                                    ParameterDeclaration parameter,
                                                                    String problem) {
        return Optional.of(new ValidationViolation(ID, declaration.qualifiedName(), parameter.javaName(),
                "Entity " + declaration.simpleName() + " constructor parameter " + parameter.javaName() + " "
                        + problem + ".",
                "Match the parameter name and type to one persistent attribute."));
    }
}
