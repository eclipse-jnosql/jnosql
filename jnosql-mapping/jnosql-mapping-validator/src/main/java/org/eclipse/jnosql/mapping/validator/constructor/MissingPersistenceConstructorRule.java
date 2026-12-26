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
 * CTR-001: a concrete entity needs an eligible persistence constructor, which is a no-argument constructor or one
 * with a parameter annotated as an identifier or a column. Overloaded constructors are valid when one is eligible.
 * Abstract types, mapped superclasses and unsupported kinds are never instantiated by the mapping.
 */
final class MissingPersistenceConstructorRule implements ValidationRule<EntityDeclaration> {

    static final String ID = "CTR-001";

    @Override
    public List<ValidationViolation> validate(EntityDeclaration declaration) {
        if (!declaration.requiresPersistenceConstructor() || declaration.constructors().isEmpty()
                || declaration.constructors().stream().anyMatch(ConstructorDeclaration::isEligible)) {
            return List.of();
        }
        String declared = String.join(", ", declaration.constructors().stream()
                .map(ConstructorDeclaration::signature).toList());
        return List.of(ValidationViolation.of(ID, declaration.qualifiedName(),
                "Entity " + declaration.simpleName() + " declares no usable persistence constructor: "
                        + declared + ".",
                "Declare a no-argument constructor or annotate the parameters of one constructor with @Id"
                        + " or @Column."));
    }
}
