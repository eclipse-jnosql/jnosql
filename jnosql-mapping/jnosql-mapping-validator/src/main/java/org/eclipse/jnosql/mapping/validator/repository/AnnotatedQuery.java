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
import org.eclipse.jnosql.mapping.validator.query.PersistentAttributes;
import org.eclipse.jnosql.mapping.validator.query.QueryPlaceholder;
import org.eclipse.jnosql.mapping.validator.query.QueryStatement;

import java.util.List;
import java.util.Optional;

/**
 * A repository method annotated with a standard {@code @Query}: the parsed query, the entity it addresses and that
 * entity's persistent attributes, the method parameters that can bind it, and the return type with the type variables
 * of the inherited interfaces substituted. The attributes are unresolved when the entity could not be determined, so
 * the rules defer. Internal implementation; not part of the supported API.
 *
 * @param repository the repository that declares the method
 * @param method     the method
 * @param statement  the parsed query
 * @param entity     how the addressed entity was resolved
 * @param attributes the persistent attributes of the entity
 * @param bindings   every method parameter, in declaration order
 * @param returnType the return type
 */
record AnnotatedQuery(RepositoryDeclaration repository, RepositoryMethod method, QueryStatement statement, EntityResolution entity,
                      PersistentAttributes attributes, List<QueryBinding> bindings, TypeSignature returnType) {

    List<QueryBinding> ordinary() {
        return bindings.stream().filter(binding -> !binding.special()).toList();
    }

    /**
     * Returns the type bound to a placeholder, by name or by position among the query parameters.
     */
    Optional<TypeSignature> typeOf(QueryPlaceholder placeholder) {
        return ordinary().stream()
                .filter(binding -> placeholder.isPositional() ? binding.position() == placeholder.position()
                        : binding.name().filter(placeholder.name()::equals).isPresent())
                .map(QueryBinding::type).findFirst();
    }
}
