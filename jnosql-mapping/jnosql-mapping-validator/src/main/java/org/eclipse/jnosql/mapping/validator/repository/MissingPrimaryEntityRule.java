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
import org.eclipse.jnosql.mapping.validator.model.RepositoryMethod;

import java.util.List;
import java.util.Optional;

/**
 * Reports operations that need the primary entity of a custom repository when it is missing or ambiguous. Repositories
 * that extend built-in interfaces are covered by the built-in repository rules.
 */
final class MissingPrimaryEntityRule implements ValidationRule<RepositoryDeclaration> {

    static final String ID = "CUR-001";

    @Override
    public List<ValidationViolation> validate(RepositoryDeclaration repository) {
        GenericHierarchy hierarchy = GenericHierarchy.of(repository);
        if (!hierarchy.builtIns().isEmpty()) {
            return List.of();
        }
        RepositoryEntities entities = new RepositoryEntities(repository, hierarchy);
        return repository.methods().stream()
                .filter(method -> isUnsatisfied(entities.of(method, Optional.empty())))
                .map(method -> violation(repository, method, entities.primary()))
                .toList();
    }

    private static boolean isUnsatisfied(EntityResolution resolution) {
        return resolution.status() == EntityResolution.Status.MISSING || resolution.status() == EntityResolution.Status.AMBIGUOUS;
    }

    private static ValidationViolation violation(RepositoryDeclaration repository, RepositoryMethod method, EntityResolution primary) {
        String problem = primary.status() == EntityResolution.Status.AMBIGUOUS
                ? "the repository manages several entities: " + primary.detail() : "the repository has no primary entity";
        return new ValidationViolation(ID, repository.name(), method.signature(),
                "Method " + method.signature() + " needs a primary entity, but " + problem + ".",
                "Return the entity from " + method.name() + ", declare it in @Find, or declare a single lifecycle entity for the repository.");
    }
}
