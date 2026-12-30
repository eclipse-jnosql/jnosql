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

final class UnsupportedAbstractMethodRule implements ValidationRule<RepositoryDeclaration> {

    static final String ID = "REP-003";

    @Override
    public List<ValidationViolation> validate(RepositoryDeclaration repository) {
        return repository.methods().stream()
                .filter(method -> RepositoryMethodClassifier.classify(repository, method) == RepositoryMethodKind.UNKNOWN)
                .map(method -> violation(repository, method))
                .toList();
    }

    private static ValidationViolation violation(RepositoryDeclaration repository, RepositoryMethod method) {
        return new ValidationViolation(ID, repository.name(), method.signature(),
                "Abstract method " + method.signature() + " has no operation annotation and its name is not a supported derived query.",
                "Annotate " + method.name() + " with an operation such as @Find, @Query, @Insert, @Update, @Save or @Delete,"
                        + " rename it to a supported query by method name, or implement it as a default method.");
    }
}
