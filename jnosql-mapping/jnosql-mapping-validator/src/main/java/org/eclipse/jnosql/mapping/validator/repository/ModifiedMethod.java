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
import org.eclipse.jnosql.mapping.validator.model.RepositoryDeclaration;
import org.eclipse.jnosql.mapping.validator.model.RepositoryMethod;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;
import org.eclipse.jnosql.mapping.validator.query.PersistentAttributes;

import java.util.List;
import java.util.Set;

/**
 * A repository method that runs a query and may be modified by ordering, limiting, projection and special parameters:
 * a {@code @Find} method, a derived query method or a {@code @Query} method. The attributes are those of the entity the
 * method targets and are unresolved when it could not be determined, so the rules defer.
 *
 * @param repository the repository that declares the method
 * @param method     the method
 * @param operation  how the query is declared
 * @param entity     the simple name of the targeted entity, or an empty string when it is not resolved
 * @param attributes the persistent attributes of the targeted entity
 * @param derived    the parsed method name of a derived query, otherwise {@code null}
 * @param returnType the return type with the type variables of the inherited interfaces substituted
 * @param parameterTypes the parameter types, substituted in the same way
 */
record ModifiedMethod(RepositoryDeclaration repository, RepositoryMethod method, Operation operation, String entity,
                      PersistentAttributes attributes, DerivedMethod derived, TypeSignature returnType,
                      List<TypeSignature> parameterTypes) {

    static final String ORDER_BY = "jakarta.data.repository.OrderBy";
    static final String FIRST = "jakarta.data.repository.First";
    static final String SELECT = "jakarta.data.repository.Select";
    private static final Set<String> PAGES = Set.of("jakarta.data.page.Page", "jakarta.data.page.CursoredPage");

    /**
     * How the query of a method is declared.
     */
    enum Operation {
        /** A {@code @Find} method, which returns what it finds. */
        FIND(true),
        /** A derived {@code find} method. */
        DERIVED_FIND(true),
        /** A derived {@code count}, {@code exists} or {@code delete} method. */
        DERIVED_OTHER(false),
        /** A method annotated with {@code @Query}, whose text declares what the modifiers would declare. */
        QUERY(false);

        private final boolean modifiable;

        Operation(boolean modifiable) {
            this.modifiable = modifiable;
        }

        boolean modifiable() {
            return modifiable;
        }
    }

    List<AnnotationDeclaration> orderings() {
        return annotations(ORDER_BY);
    }

    List<AnnotationDeclaration> selections() {
        return annotations(SELECT);
    }

    List<AnnotationDeclaration> first() {
        return annotations(FIRST);
    }

    List<TypeSignature> specials() {
        return parameterTypes.stream().filter(LifecycleSignature::isSpecial).toList();
    }

    List<TypeSignature> specials(String type) {
        return specials().stream().filter(special -> special.type().name().equals(type)).toList();
    }

    /**
     * Returns the element of the result, looking through containers, pages, optionals and asynchronous results.
     */
    TypeSignature element() {
        return RepositoryEntities.unwrap(returnType);
    }

    /**
     * Indicates whether the result is a page, possibly inside an asynchronous or optional wrapper.
     */
    boolean paginated() {
        TypeSignature current = returnType;
        while (!current.arguments().isEmpty()) {
            String name = current.type().name();
            if (PAGES.contains(name)) {
                return true;
            }
            current = current.arguments().get(0);
        }
        return false;
    }

    String entityName() {
        return entity.isEmpty() ? "the entity" : entity;
    }

    private List<AnnotationDeclaration> annotations(String name) {
        return method.annotations().stream().filter(annotation -> annotation.name().equals(name)).toList();
    }
}
