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
import org.eclipse.jnosql.mapping.validator.model.RepositoryParameter;
import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import java.util.List;
import java.util.Map;

final class RepositoryFixtures {

    static final String REPOSITORY_NAME = "com.acme.PersonRepository";
    static final String PERSON_NAME = "com.acme.Person";
    static final TypeSignature PERSON = TypeSignature.of(TypeDescriptor.of(PERSON_NAME));
    static final TypeSignature STRING = TypeSignature.of(TypeDescriptor.of("java.lang.String"));
    static final TypeSignature VOID = TypeSignature.primitive("void");
    static final Map<String, List<AnnotationDeclaration>> JNOSQL_PERSON =
            Map.of(PERSON_NAME, List.of(AnnotationDeclaration.of(RepositoryOwnershipResolver.ENTITY)));

    private RepositoryFixtures() {
    }

    static AnnotationDeclaration annotation(OperationAnnotation operation) {
        return AnnotationDeclaration.of(operation.annotation());
    }

    static TypeSignature crud(TypeSignature entity) {
        return TypeSignature.parameterized(TypeDescriptor.of("jakarta.data.repository.CrudRepository"), List.of(entity, STRING));
    }

    static RepositoryMethod method(String name, MethodKind kind, String declaringType, AnnotationDeclaration... annotations) {
        return new RepositoryMethod(name, VOID, List.of(), List.of(annotations), kind, declaringType);
    }

    static RepositoryMethod abstractMethod(String name, AnnotationDeclaration... annotations) {
        return method(name, MethodKind.ABSTRACT, REPOSITORY_NAME, annotations);
    }

    static RepositoryMethod inherited(String name, String declaringType, TypeSignature returnType, AnnotationDeclaration... annotations) {
        return new RepositoryMethod(name, returnType, List.of(new RepositoryParameter("value", STRING, List.of())),
                List.of(annotations), MethodKind.ABSTRACT, declaringType);
    }

    static RepositoryDeclaration jnosql(RepositoryMethod... methods) {
        return repository(RepositoryOwnershipResolver.PROVIDER, true, List.of(crud(PERSON)), JNOSQL_PERSON, methods);
    }

    static RepositoryDeclaration repository(String provider, boolean interfaceType, List<TypeSignature> interfaces,
                                            Map<String, List<AnnotationDeclaration>> types, RepositoryMethod... methods) {
        return new RepositoryDeclaration(REPOSITORY_NAME, provider, interfaces,
                List.of(AnnotationDeclaration.of(RepositoryOwnershipResolver.REPOSITORY)), List.of(methods), interfaceType, types);
    }
}
