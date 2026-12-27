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

import org.eclipse.jnosql.mapping.validator.model.RepositoryMethod;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * The mutually exclusive annotations that select the operation of a repository method, in precedence order.
 * Modifiers such as {@code @OrderBy}, {@code @First} and {@code @Select} are not operation annotations.
 */
enum OperationAnnotation {
    INSERT("jakarta.data.repository.Insert", RepositoryMethodKind.LIFECYCLE),
    SAVE("jakarta.data.repository.Save", RepositoryMethodKind.LIFECYCLE),
    DELETE("jakarta.data.repository.Delete", RepositoryMethodKind.LIFECYCLE),
    UPDATE("jakarta.data.repository.Update", RepositoryMethodKind.LIFECYCLE),
    QUERY("jakarta.data.repository.Query", RepositoryMethodKind.EXPLICIT_QUERY),
    FIND("jakarta.data.repository.Find", RepositoryMethodKind.PARAMETER_BASED);

    private final String annotation;
    private final RepositoryMethodKind kind;

    OperationAnnotation(String annotation, RepositoryMethodKind kind) {
        this.annotation = annotation;
        this.kind = kind;
    }

    String annotation() {
        return annotation;
    }

    RepositoryMethodKind kind() {
        return kind;
    }

    String simpleName() {
        return "@" + annotation.substring(annotation.lastIndexOf('.') + 1);
    }

    static List<OperationAnnotation> declaredOn(RepositoryMethod method) {
        return Arrays.stream(values()).filter(operation -> method.annotation(operation.annotation).isPresent()).toList();
    }

    static Optional<OperationAnnotation> effectiveOn(RepositoryMethod method) {
        return declaredOn(method).stream().findFirst();
    }
}
