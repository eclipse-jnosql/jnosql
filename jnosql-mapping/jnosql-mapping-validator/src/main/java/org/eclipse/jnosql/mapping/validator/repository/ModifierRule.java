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
 * The shared skeleton of the rules that inspect the modifiers and special parameters of a query method. A rule
 * examines one method and returns what is wrong with it. Internal implementation; not part of the supported API.
 */
abstract class ModifierRule implements ValidationRule<RepositoryDeclaration> {

    private final String id;

    ModifierRule(String id) {
        this.id = id;
    }

    abstract List<AutomaticQueryRule.Finding> inspect(ModifiedMethod method);

    @Override
    public List<ValidationViolation> validate(RepositoryDeclaration repository) {
        return ModifiedMethods.of(repository).stream()
                .flatMap(method -> inspect(method).stream().map(finding -> new ValidationViolation(id, repository.name(),
                        method.method().signature(), "Method " + method.method().signature() + " " + finding.problem() + ".", finding.action())))
                .toList();
    }
}
