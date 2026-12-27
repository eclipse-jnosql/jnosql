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
import java.util.Optional;

/**
 * Reports a redeclared built-in operation that selects a different operation through an annotation, such as
 * {@code @Query} on {@code findAll()}. Return types are not compared because the Java compiler rejects them.
 */
final class BuiltInOverrideRule implements ValidationRule<RepositoryDeclaration> {

    static final String ID = "BIR-004";

    private static final List<BuiltInOperation> OPERATIONS = List.of(
            BuiltInOperation.of("save", 1, OperationAnnotation.SAVE),
            BuiltInOperation.of("saveAll", 1, OperationAnnotation.SAVE),
            BuiltInOperation.of("insert", 1, OperationAnnotation.INSERT),
            BuiltInOperation.of("insertAll", 1, OperationAnnotation.INSERT),
            BuiltInOperation.of("update", 1, OperationAnnotation.UPDATE),
            BuiltInOperation.of("updateAll", 1, OperationAnnotation.UPDATE),
            BuiltInOperation.of("delete", 1, OperationAnnotation.DELETE),
            BuiltInOperation.of("deleteById", 1, OperationAnnotation.DELETE),
            BuiltInOperation.of("deleteAll", 1, OperationAnnotation.DELETE),
            BuiltInOperation.of("findById", 1, null),
            BuiltInOperation.of("findAll", 0, null),
            BuiltInOperation.of("findAll", 2, null));

    @Override
    public List<ValidationViolation> validate(RepositoryDeclaration repository) {
        if (GenericHierarchy.of(repository).builtIns().isEmpty()) {
            return List.of();
        }
        return repository.methods().stream()
                .filter(method -> method.kind() == MethodKind.ABSTRACT && method.declaringType().equals(repository.name()))
                .filter(BuiltInOverrideRule::changesOperation)
                .map(method -> ValidationViolation.of(ID, repository.name(),
                        "Method " + method.signature() + " overrides a built-in operation with a different operation annotation.",
                        "Remove the annotation from " + method.name() + " or rename the method to declare a new operation."))
                .toList();
    }

    private static boolean changesOperation(RepositoryMethod method) {
        List<OperationAnnotation> declared = OperationAnnotation.declaredOn(method);
        return OPERATIONS.stream().filter(operation -> operation.matches(method))
                .anyMatch(operation -> declared.stream().anyMatch(annotation -> !operation.natural().equals(Optional.of(annotation))));
    }

    private record BuiltInOperation(String name, int parameters, Optional<OperationAnnotation> natural) {

        static BuiltInOperation of(String name, int parameters, OperationAnnotation natural) {
            return new BuiltInOperation(name, parameters, Optional.ofNullable(natural));
        }

        boolean matches(RepositoryMethod method) {
            return method.name().equals(name) && method.parameters().size() == parameters;
        }
    }
}
