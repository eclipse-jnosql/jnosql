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

import java.util.List;

/**
 * CTR-002: at most one constructor may be explicitly annotated as the persistence constructor. A no-argument
 * constructor next to one annotated constructor, and ordinary unannotated overloads, are valid.
 */
final class MultipleAnnotatedConstructorsRule implements ValidationRule<EntityDeclaration> {

    static final String ID = "CTR-002";

    @Override
    public List<ValidationViolation> validate(EntityDeclaration declaration) {
        List<ConstructorDeclaration> annotated = declaration.annotatedConstructors();
        if (!declaration.requiresPersistenceConstructor() || annotated.size() < 2) {
            return List.of();
        }
        List<String> signatures = annotated.stream().map(ConstructorDeclaration::signature).sorted().toList();
        return List.of(new ValidationViolation(ID, declaration.qualifiedName(), signatures.getFirst(),
                "Entity " + declaration.simpleName() + " declares multiple annotated persistence constructors: "
                        + String.join(", ", signatures) + ".",
                "Retain one unambiguous persistence constructor."));
    }
}
