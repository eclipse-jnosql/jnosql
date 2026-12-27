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
import java.util.stream.Collectors;

final class ConflictingOperationAnnotationsRule implements ValidationRule<RepositoryDeclaration> {

    static final String ID = "REP-002";

    @Override
    public List<ValidationViolation> validate(RepositoryDeclaration repository) {
        return repository.methods().stream()
                .filter(method -> OperationAnnotation.declaredOn(method).size() > 1)
                .map(method -> violation(repository, method))
                .toList();
    }

    private static ValidationViolation violation(RepositoryDeclaration repository, RepositoryMethod method) {
        String operations = OperationAnnotation.declaredOn(method).stream()
                .map(OperationAnnotation::simpleName).collect(Collectors.joining(", "));
        return new ValidationViolation(ID, repository.name(), method.signature(),
                "Method " + method.signature() + " declares multiple operation annotations: " + operations + ".",
                "Retain a single operation annotation on " + method.name() + ".");
    }
}
