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
import java.util.Optional;

/**
 * Reports a redeclared built-in operation that selects a different operation through an annotation, such as
 * {@code @Query} on {@code findAll()}. Return types are not compared because the Java compiler rejects them.
 */
final class BuiltInOverrideRule implements ValidationRule<RepositoryDeclaration> {

    static final String ID = "BIR-004";

    private static final String ITERABLE = "java.lang.Iterable";
    private static final String PAGE_REQUEST = "jakarta.data.page.PageRequest";
    private static final String ORDER = "jakarta.data.Order";

    private static final List<BuiltInOperation> OPERATIONS = List.of(
            BuiltInOperation.of("save", OperationAnnotation.SAVE, Role.ENTITY),
            BuiltInOperation.of("saveAll", OperationAnnotation.SAVE, Role.BATCH),
            BuiltInOperation.of("insert", OperationAnnotation.INSERT, Role.ENTITY),
            BuiltInOperation.of("insertAll", OperationAnnotation.INSERT, Role.BATCH),
            BuiltInOperation.of("update", OperationAnnotation.UPDATE, Role.ENTITY),
            BuiltInOperation.of("updateAll", OperationAnnotation.UPDATE, Role.BATCH),
            BuiltInOperation.of("delete", OperationAnnotation.DELETE, Role.ENTITY),
            BuiltInOperation.of("deleteById", OperationAnnotation.DELETE, Role.KEY),
            BuiltInOperation.of("deleteAll", OperationAnnotation.DELETE, Role.BATCH),
            BuiltInOperation.of("findById", null, Role.KEY),
            BuiltInOperation.of("findAll", null),
            BuiltInOperation.of("findAll", null, Role.PAGE_REQUEST, Role.ORDER));

    @Override
    public List<ValidationViolation> validate(RepositoryDeclaration repository) {
        List<TypeSignature> builtIns = GenericHierarchy.of(repository).builtIns();
        if (builtIns.isEmpty()) {
            return List.of();
        }
        return repository.methods().stream()
                .filter(method -> method.kind() == MethodKind.ABSTRACT && method.declaringType().equals(repository.name()))
                .filter(method -> changesOperation(method, builtIns))
                .map(method -> ValidationViolation.of(ID, repository.name(),
                        "Method " + method.signature() + " overrides a built-in operation with a different operation annotation.",
                        "Remove the annotation from " + method.name() + " or rename the method to declare a new operation."))
                .toList();
    }

    private static boolean changesOperation(RepositoryMethod method, List<TypeSignature> builtIns) {
        List<OperationAnnotation> declared = OperationAnnotation.declaredOn(method);
        return OPERATIONS.stream().filter(operation -> operation.overriddenBy(method, builtIns))
                .anyMatch(operation -> declared.stream().anyMatch(annotation -> !operation.natural().equals(Optional.of(annotation))));
    }

    private enum Role {
        ENTITY, KEY, BATCH, PAGE_REQUEST, ORDER
    }

    private record BuiltInOperation(String name, Optional<OperationAnnotation> natural, List<Role> roles) {

        static BuiltInOperation of(String name, OperationAnnotation natural, Role... roles) {
            return new BuiltInOperation(name, Optional.ofNullable(natural), List.of(roles));
        }

        /**
         * A redeclared method overrides the built-in only when each parameter has the type that one inherited built-in
         * interface declares for it, so an overload with other parameter types is a new operation.
         */
        boolean overriddenBy(RepositoryMethod method, List<TypeSignature> builtIns) {
            return method.name().equals(name) && method.parameters().size() == roles.size()
                    && builtIns.stream().anyMatch(builtIn -> matches(method, builtIn));
        }

        private boolean matches(RepositoryMethod method, TypeSignature builtIn) {
            for (int index = 0; index < roles.size(); index++) {
                if (!accepts(roles.get(index), method.parameters().get(index).type(), builtIn)) {
                    return false;
                }
            }
            return true;
        }

        private static boolean accepts(Role role, TypeSignature type, TypeSignature builtIn) {
            if (!type.isResolved()) {
                return false;
            }
            return switch (role) {
                case ENTITY -> isArgument(builtIn, 0, type, 0);
                case KEY -> isArgument(builtIn, 1, type, 0);
                case BATCH -> type.arrayDimensions() == 0 ? type.type().supertypes().contains(ITERABLE) : isArgument(builtIn, 0, type, 1);
                case PAGE_REQUEST -> type.arrayDimensions() == 0 && PAGE_REQUEST.equals(type.type().name());
                case ORDER -> type.arrayDimensions() == 0 && ORDER.equals(type.type().name());
            };
        }

        private static boolean isArgument(TypeSignature builtIn, int position, TypeSignature type, int dimensions) {
            return builtIn.arguments().size() > position && type.arrayDimensions() == dimensions
                    && builtIn.arguments().get(position).type().name().equals(type.type().name());
        }
    }
}
