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
import org.eclipse.jnosql.mapping.validator.model.MethodKind;
import org.eclipse.jnosql.mapping.validator.model.RepositoryDeclaration;
import org.eclipse.jnosql.mapping.validator.model.RepositoryMethod;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Reports inherited abstract methods with the same signature whose contracts disagree, unless the repository redeclares
 * the method. Contracts disagree when both declare operation annotations that differ, or when both return resolved
 * types that are incompatible. Unresolved return types are never reported.
 */
final class ConflictingInheritedContractsRule implements ValidationRule<RepositoryDeclaration> {

    static final String ID = "REP-004";

    @Override
    public List<ValidationViolation> validate(RepositoryDeclaration repository) {
        Map<String, List<RepositoryMethod>> bySignature = repository.methods().stream()
                .filter(method -> method.kind() == MethodKind.ABSTRACT)
                .collect(Collectors.groupingBy(RepositoryMethod::contractKey));
        return bySignature.values().stream()
                .filter(methods -> methods.stream().noneMatch(method -> method.declaringType().equals(repository.name())))
                .filter(ConflictingInheritedContractsRule::conflicting)
                .map(methods -> violation(repository, methods.get(0)))
                .toList();
    }

    private static boolean conflicting(List<RepositoryMethod> methods) {
        RepositoryMethod first = methods.get(0);
        return methods.stream().skip(1).anyMatch(other -> !first.declaringType().equals(other.declaringType())
                && (conflictingOperations(first, other) || incompatibleReturnTypes(first, other)));
    }

    private static boolean conflictingOperations(RepositoryMethod first, RepositoryMethod other) {
        List<OperationAnnotation> firstOperations = OperationAnnotation.declaredOn(first);
        List<OperationAnnotation> otherOperations = OperationAnnotation.declaredOn(other);
        return !firstOperations.isEmpty() && !otherOperations.isEmpty() && !firstOperations.equals(otherOperations);
    }

    private static boolean incompatibleReturnTypes(RepositoryMethod first, RepositoryMethod other) {
        return !first.returnType().type().isCompatibleWith(other.returnType().type());
    }

    private static ValidationViolation violation(RepositoryDeclaration repository, RepositoryMethod method) {
        return new ValidationViolation(ID, repository.name(), method.signature(),
                "Method " + method.signature() + " is inherited from multiple interfaces with conflicting contracts.",
                "Redeclare " + method.name() + " in " + repository.simpleName() + " with a single operation annotation and return type.");
    }
}
