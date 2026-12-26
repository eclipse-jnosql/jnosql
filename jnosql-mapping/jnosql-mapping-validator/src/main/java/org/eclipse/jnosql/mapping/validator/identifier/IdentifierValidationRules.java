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

import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;

import java.util.List;

/**
 * The identifier rules, selected explicitly. Internal implementation; not part of the supported API.
 */
public final class IdentifierValidationRules {

    private IdentifierValidationRules() {
    }

    /**
     * Returns the identifier rules that need no provider knowledge: ID-002, ID-003 and ID-004.
     * ID-001 is {@link MissingIdentifierRule}, which the caller adds with the identity requirement it knows.
     *
     * @return the unmodifiable rules
     */
    public static List<ValidationRule<EntityDeclaration>> rules() {
        return List.of(new MultipleIdentifiersRule(),
                new UnsupportedIdentifierTypeRule(),
                new ConstructorIdentifierBindingRule());
    }
}
