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
 * Reports methods whose declared entity source is established to be invalid or contradictory. Lifecycle operations are
 * left to the lifecycle rules. Unresolved sources are deferred, and a repository may legitimately target several entities.
 */
final class InvalidMethodEntityRule implements ValidationRule<RepositoryDeclaration> {

    static final String ID = "CUR-002";

    @Override
    public List<ValidationViolation> validate(RepositoryDeclaration repository) {
        RepositoryEntities entities = RepositoryEntities.of(repository);
        return repository.methods().stream()
                .filter(method -> RepositoryMethodClassifier.classify(repository, method) != RepositoryMethodKind.LIFECYCLE)
                .map(method -> violation(repository, method, entities.of(method, Optional.empty())))
                .flatMap(Optional::stream)
                .toList();
    }

    private static Optional<ValidationViolation> violation(RepositoryDeclaration repository, RepositoryMethod method,
                                                           EntityResolution resolution) {
        if (resolution.status() != EntityResolution.Status.INVALID && resolution.status() != EntityResolution.Status.CONTRADICTORY) {
            return Optional.empty();
        }
        return Optional.of(new ValidationViolation(ID, repository.name(), method.signature(),
                "Method " + method.signature() + " has an invalid entity source: " + resolution.detail() + ".",
                "Use a type annotated with @Entity as the entity of " + method.name() + ", and keep its declared sources consistent."));
    }
}
