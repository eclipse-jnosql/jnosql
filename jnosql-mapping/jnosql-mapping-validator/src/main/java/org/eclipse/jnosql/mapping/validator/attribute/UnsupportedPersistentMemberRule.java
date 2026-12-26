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
import org.eclipse.jnosql.mapping.validator.model.StaticMember;

import java.util.List;

/**
 * ATR-003: a static field cannot be a persistent property of an instance. Final fields, non-public fields and
 * record components are supported and unannotated fields are intentionally unmapped, so none is reported.
 */
final class UnsupportedPersistentMemberRule implements ValidationRule<EntityDeclaration> {

    static final String ID = "ATR-003";

    @Override
    public List<ValidationViolation> validate(EntityDeclaration declaration) {
        if (!declaration.hasAttributeMapping()) {
            return List.of();
        }
        return declaration.staticMembers().stream().filter(StaticMember::mapped)
                .map(member -> new ValidationViolation(ID, declaration.qualifiedName(), member.property(),
                        (declaration.isEntity() ? "Entity " : "Embeddable ") + declaration.simpleName() + " maps the static field " + member.property()
                                + ", which is not an instance property.",
                        "Map an instance field or remove the mapping annotation."))
                .toList();
    }
}
