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
import org.eclipse.jnosql.mapping.validator.model.RepositoryParameter;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * {@code AUT-004}: {@code @By} on a parameter or operation that does not bind conditions: a special parameter, or a
 * method whose operation is an insert, update, save, lifecycle deletion or explicit query. Methods without an operation
 * annotation and the methods of the built-in repository interfaces are not judged.
 */
final class UnsupportedByRule implements ValidationRule<RepositoryDeclaration> {

    static final String ID = "AUT-004";

    private static final Set<OperationAnnotation> UNSUPPORTED = Set.of(OperationAnnotation.INSERT, OperationAnnotation.UPDATE,
            OperationAnnotation.SAVE, OperationAnnotation.QUERY, OperationAnnotation.DELETE);

    @Override
    public List<ValidationViolation> validate(RepositoryDeclaration repository) {
        RepositoryEntities entities = RepositoryEntities.of(repository);
        return repository.methods().stream()
                .filter(method -> !GenericHierarchy.BUILT_IN_INTERFACES.contains(method.declaringType()))
                .flatMap(method -> method.parameters().stream()
                        .filter(parameter -> parameter.annotation(JakartaConstraints.BY).isPresent())
                        .map(parameter -> reason(entities, method, parameter)
                                .map(reason -> new ValidationViolation(ID, repository.name(), method.signature(),
                                        "Method " + method.signature() + " annotates the parameter '" + parameter.name() + "' with @By, "
                                                + reason + ".", "Remove @By from the parameter."))))
                .flatMap(Optional::stream)
                .toList();
    }

    private Optional<String> reason(RepositoryEntities entities, RepositoryMethod method, RepositoryParameter parameter) {
        if (LifecycleSignature.isSpecial(entities.substituted(method, parameter.type()))) {
            return Optional.of("but it is a special parameter, not a condition");
        }
        List<OperationAnnotation> operations = OperationAnnotation.declaredOn(method);
        if (operations.size() != 1 || !UNSUPPORTED.contains(operations.get(0))) {
            return Optional.empty();
        }
        boolean parameterBasedDeletion = operations.get(0) == OperationAnnotation.DELETE
                && entities.signature(method).deletion() == LifecycleSignature.Deletion.PARAMETER_BASED;
        return parameterBasedDeletion ? Optional.empty() : Optional.of("but " + operations.get(0).simpleName() + " does not bind conditions");
    }
}
