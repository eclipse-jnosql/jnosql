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
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;

import java.util.List;

/**
 * ID-002: an entity must not declare several distinct logical identifiers, locally or through inheritance.
 * The occurrences of one property on a record component, its field and its constructor parameter are one identifier.
 */
final class MultipleIdentifiersRule implements ValidationRule<EntityDeclaration> {

    static final String ID = "ID-002";

    @Override
    public List<ValidationViolation> validate(EntityDeclaration declaration) {
        if (!declaration.isEntity()) {
            return List.of();
        }
        LogicalIdentifiers identifiers = LogicalIdentifiers.of(declaration);
        if (!identifiers.isAmbiguous()) {
            return List.of();
        }
        String properties = identifiers.describeProperties();
        return List.of(new ValidationViolation(ID, declaration.qualifiedName(), properties.replace(" and ", ", "),
                "Entity " + declaration.simpleName() + " declares multiple logical identifiers: " + properties + ".",
                "Retain a single effective identifier."));
    }
}
