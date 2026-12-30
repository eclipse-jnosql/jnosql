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

import org.eclipse.jnosql.mapping.validator.model.RepositoryDeclaration;
import org.eclipse.jnosql.mapping.validator.model.RepositoryMethod;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import java.util.ArrayList;
import java.util.List;

/**
 * Selects the methods whose query the ordering, limiting, projection and special parameter rules inspect, reusing the
 * selection of the automatic, derived and annotated queries so a method is judged under exactly one declaration. A
 * derived method the parser rejects is left to its own syntax rule.
 */
final class ModifiedMethods {

    private ModifiedMethods() {
    }

    static List<ModifiedMethod> of(RepositoryDeclaration repository) {
        RepositoryEntities entities = RepositoryEntities.of(repository);
        List<ModifiedMethod> methods = new ArrayList<>();
        for (AutomaticQuery query : AutomaticQueries.of(repository)) {
            if (query.find()) {
                methods.add(new ModifiedMethod(repository, query.method(), ModifiedMethod.Operation.FIND, query.entity().isEmpty() ? "" : query.entityName(),
                        query.attributes(), null, entities.substituted(query.method(), query.method().returnType()), parameters(entities, query.method())));
            }
        }
        for (DerivedQuery query : DerivedQueries.of(repository)) {
            if (query.parsed().valid()) {
                ModifiedMethod.Operation operation = query.parsed().action() == DerivedAction.FIND
                        ? ModifiedMethod.Operation.DERIVED_FIND : ModifiedMethod.Operation.DERIVED_OTHER;
                methods.add(new ModifiedMethod(repository, query.method(), operation, query.entity(), query.attributes(), query.parsed(),
                        entities.substituted(query.method(), query.method().returnType()), parameters(entities, query.method())));
            }
        }
        for (AnnotatedQuery query : AnnotatedQueries.of(repository)) {
            methods.add(new ModifiedMethod(repository, query.method(), ModifiedMethod.Operation.QUERY, "", query.attributes(), null, query.returnType(),
                    parameters(entities, query.method())));
        }
        return methods;
    }

    private static List<TypeSignature> parameters(RepositoryEntities entities, RepositoryMethod method) {
        return method.parameters().stream().map(parameter -> entities.substituted(method, parameter.type())).toList();
    }
}
