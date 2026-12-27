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

import org.eclipse.jnosql.mapping.validator.model.AnnotationDeclaration;
import org.eclipse.jnosql.mapping.validator.model.MethodKind;
import org.eclipse.jnosql.mapping.validator.model.RepositoryDeclaration;
import org.eclipse.jnosql.mapping.validator.model.RepositoryMethod;

import java.util.List;
import java.util.Set;

/**
 * Classifies a repository method by the contract that executes it, following the precedence of the reflection mapping:
 * implemented methods, built-in operations, provider operations and explicit operation annotations come before the
 * method name, so a method name never overrides an annotation.
 */
final class RepositoryMethodClassifier {

    private static final Set<String> BUILT_IN_INTERFACES = Set.of(
            "jakarta.data.repository.CrudRepository",
            "jakarta.data.repository.BasicRepository",
            "jakarta.data.repository.DataRepository",
            "org.eclipse.jnosql.mapping.NoSQLRepository");
    private static final List<String> NAME_PREFIXES = List.of("find", "delete", "count", "exists");
    private static final String CURSORED_PAGE = "jakarta.data.page.CursoredPage";
    private static final String OBJECT = "java.lang.Object";

    private RepositoryMethodClassifier() {
    }

    static RepositoryMethodKind classify(RepositoryDeclaration repository, RepositoryMethod method) {
        if (method.kind() != MethodKind.ABSTRACT) {
            return RepositoryMethodKind.IMPLEMENTED;
        }
        if (OBJECT.equals(method.declaringType())) {
            return RepositoryMethodKind.OBJECT_METHOD;
        }
        if (BUILT_IN_INTERFACES.contains(method.declaringType())) {
            return RepositoryMethodKind.BUILT_IN;
        }
        if (method.annotations().stream().anyMatch(AnnotationDeclaration::providerQuery)) {
            return RepositoryMethodKind.PROVIDER_OPERATION;
        }
        return OperationAnnotation.declaredOn(method).stream().findFirst().map(OperationAnnotation::kind)
                .orElseGet(() -> classifyUnannotated(repository, method));
    }

    private static RepositoryMethodKind classifyUnannotated(RepositoryDeclaration repository, RepositoryMethod method) {
        if (CURSORED_PAGE.equals(method.returnType().type().name())) {
            return RepositoryMethodKind.CURSOR_PAGINATION;
        }
        if (NAME_PREFIXES.stream().anyMatch(method.name()::startsWith)) {
            return RepositoryMethodKind.QUERY_BY_METHOD_NAME;
        }
        return repository.name().equals(method.declaringType()) ? RepositoryMethodKind.UNKNOWN : RepositoryMethodKind.CUSTOM_REPOSITORY;
    }
}
