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
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;

import java.util.List;

/**
 * CNV-005: a converter on a static field that is not mapped cannot take part in mapping. A mapped static field is
 * reported once as ATR-003.
 */
final class UnsupportedConverterMemberRule implements ValidationRule<EntityDeclaration> {

    static final String ID = "CNV-005";

    @Override
    public List<ValidationViolation> validate(EntityDeclaration declaration) {
        if (!declaration.hasAttributeMapping()) {
            return List.of();
        }
        return declaration.staticMembers().stream().filter(member -> member.converted() && !member.mapped())
                .map(member -> new ValidationViolation(ID, declaration.qualifiedName(), member.property(),
                        (declaration.isEntity() ? "Entity " : "Embeddable ") + declaration.simpleName() + " declares a converter on the static field "
                                + member.property() + ", which cannot be persisted.",
                        "Remove the converter or map an instance field."))
                .toList();
    }
}
