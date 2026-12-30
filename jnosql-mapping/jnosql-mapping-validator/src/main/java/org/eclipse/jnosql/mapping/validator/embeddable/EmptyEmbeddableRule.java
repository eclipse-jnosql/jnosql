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
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;

import java.util.List;

/**
 * EMB-004: the embeddable contract requires at least one mapped attribute, because the state of an instance is
 * stored in the structure of its owner and an embeddable without attributes would store nothing. Inherited
 * attributes count. Unsupported kinds are reported by the declaration rules of the entity family, not here.
 */
final class EmptyEmbeddableRule implements ValidationRule<EntityDeclaration> {

    static final String ID = "EMB-004";

    @Override
    public List<ValidationViolation> validate(EntityDeclaration declaration) {
        if (!declaration.embeddable() || declaration.entity() || declaration.unsupportedKind()
                || !declaration.attributes().isEmpty()) {
            return List.of();
        }
        return List.of(ValidationViolation.of(ID, declaration.qualifiedName(),
                "Embeddable " + declaration.simpleName() + " declares no persistent attributes.",
                "Declare or inherit at least one mapped attribute."));
    }
}
