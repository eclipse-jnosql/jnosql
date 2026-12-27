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
import org.eclipse.jnosql.mapping.validator.model.ConstructorDeclaration;
import org.eclipse.jnosql.mapping.validator.model.ParameterDeclaration;

import java.util.List;
import java.util.Optional;

/**
 * CTR-003: the selected annotated constructor of a class must map all its parameters, because the mapping binds
 * parameters by their mapped name and an unannotated parameter has none. Record components are named by the
 * record itself, so records are not restricted. Competing annotated constructors are CTR-002.
 */
final class InconsistentConstructorParametersRule implements ValidationRule<EntityDeclaration> {

    static final String ID = "CTR-003";

    @Override
    public List<ValidationViolation> validate(EntityDeclaration declaration) {
        if (!declaration.requiresPersistenceConstructor() || declaration.record()) {
            return List.of();
        }
        return declaration.selectedAnnotatedConstructor().stream()
                .map(constructor -> violation(declaration, constructor))
                .flatMap(Optional::stream)
                .toList();
    }

    private static Optional<ValidationViolation> violation(EntityDeclaration declaration,
                                                                    ConstructorDeclaration constructor) {
        List<String> unmapped = constructor.parameters().stream().filter(parameter -> !parameter.mapped())
                .map(ParameterDeclaration::javaName).toList();
        if (unmapped.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new ValidationViolation(ID, declaration.qualifiedName(),
                constructor.signature(),
                "Entity " + declaration.simpleName() + " persistence constructor " + constructor.signature()
                        + " mixes mapped and unmapped parameters: " + String.join(", ", unmapped) + ".",
                "Annotate every parameter with @Id or @Column, or select a different persistence constructor."));
    }
}
