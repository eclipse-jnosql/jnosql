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
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Reports abstract methods inherited from a generic interface that the repository extends without type arguments, so
 * the types of the inherited contract can never be resolved. Interfaces the reader could not resolve are deferred.
 */
final class UnresolvedInheritedContractRule implements ValidationRule<RepositoryDeclaration> {

    static final String ID = "CUR-003";

    @Override
    public List<ValidationViolation> validate(RepositoryDeclaration repository) {
        GenericHierarchy hierarchy = GenericHierarchy.of(repository);
        return repository.methods().stream()
                .filter(method -> method.kind() == MethodKind.ABSTRACT && !method.declaringType().equals(repository.name()))
                .filter(method -> isRawContract(hierarchy.reached().get(method.declaringType()), method))
                .map(method -> new ValidationViolation(ID, repository.name(), method.signature(),
                        "Method " + method.signature() + " is inherited from " + method.declaringType()
                                + ", which is extended without type arguments, so its contract cannot be resolved.",
                        "Provide the type arguments of " + method.declaringType() + " in " + repository.simpleName() + "."))
                .toList();
    }

    private static boolean isRawContract(GenericHierarchy.Reached reached, RepositoryMethod method) {
        if (reached == null || !reached.raw()) {
            return false;
        }
        Set<String> parameters = Set.copyOf(reached.typeParameters());
        return Stream.concat(Stream.of(method.returnType()), method.parameters().stream().map(parameter -> parameter.type()))
                .anyMatch(type -> mentions(type, parameters));
    }

    private static boolean mentions(TypeSignature signature, Set<String> parameters) {
        return !signature.type().isResolved() && parameters.contains(signature.type().name())
                || signature.arguments().stream().anyMatch(argument -> mentions(argument, parameters));
    }
}
