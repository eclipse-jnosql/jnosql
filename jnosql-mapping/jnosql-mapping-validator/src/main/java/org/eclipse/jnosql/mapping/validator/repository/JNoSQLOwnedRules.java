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
package org.eclipse.jnosql.mapping.validator.repository;

import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.model.RepositoryDeclaration;

import java.util.List;

/**
 * Applies the rules only to repositories confirmed to belong to Eclipse JNoSQL. The ownership is resolved once per
 * repository, and foreign or undetermined repositories are not inspected any further.
 */
record JNoSQLOwnedRules(List<ValidationRule<RepositoryDeclaration>> rules) implements ValidationRule<RepositoryDeclaration> {

    JNoSQLOwnedRules {
        rules = List.copyOf(rules);
    }

    @Override
    public List<ValidationViolation> validate(RepositoryDeclaration repository) {
        if (RepositoryOwnershipResolver.resolve(repository) != RepositoryOwnership.JNOSQL) {
            return List.of();
        }
        return rules.stream().flatMap(rule -> rule.validate(repository).stream()).toList();
    }
}
