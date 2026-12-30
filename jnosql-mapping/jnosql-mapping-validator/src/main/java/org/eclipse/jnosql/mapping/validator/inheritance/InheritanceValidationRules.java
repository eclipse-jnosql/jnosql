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
package org.eclipse.jnosql.mapping.validator.inheritance;

import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.model.InheritanceCatalog;

import java.util.List;

/**
 * The inheritance rules, selected explicitly. Internal implementation; not part of the supported API.
 */
public final class InheritanceValidationRules {

    private InheritanceValidationRules() {
    }

    /**
     * Returns the inheritance rules: INH-001, INH-002 and INH-003.
     *
     * @return the unmodifiable rules
     */
    public static List<ValidationRule<InheritanceCatalog>> rules() {
        return List.of(new ConflictingInheritanceConfigurationRule(),
                new DuplicateDiscriminatorValueRule(),
                new DiscriminatorColumnCollisionRule());
    }
}
