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

import java.util.List;

/**
 * CTR-005: a persistence constructor cannot be invoked when the type is a non-static member class, because it
 * needs an enclosing instance the mapping cannot supply. Visibility is never a violation, since the mapping
 * invokes non-public constructors.
 */
final class UnsupportedConstructorDeclarationRule implements ValidationRule<EntityDeclaration> {

    static final String ID = "CTR-005";

    @Override
    public List<ValidationViolation> validate(EntityDeclaration declaration) {
        if (!declaration.requiresPersistenceConstructor() || !declaration.innerClass()) {
            return List.of();
        }
        return List.of(ValidationViolation.of(ID, declaration.qualifiedName(),
                "Entity " + declaration.simpleName() + " is a non-static inner class, so its constructor"
                        + " cannot be invoked without an enclosing instance.",
                "Declare the class static or move it to the top level."));
    }
}
