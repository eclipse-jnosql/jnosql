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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Selects the derived query methods of a repository: abstract methods that no annotation, built-in operation, provider
 * operation or implementation claims and whose name starts with a derived action. The entity comes from the entity
 * inference, not from here.
 */
final class DerivedQueries {

    private DerivedQueries() {
    }

    static List<DerivedQuery> of(RepositoryDeclaration repository) {
        RepositoryEntities entities = RepositoryEntities.of(repository);
        return repository.methods().stream()
                .filter(method -> RepositoryMethodClassifier.classify(repository, method) == RepositoryMethodKind.QUERY_BY_METHOD_NAME)
                .flatMap(method -> DerivedAction.of(method.name()).map(action -> query(repository, method, action, entities)).stream())
                .toList();
    }

    private static DerivedQuery query(RepositoryDeclaration repository, RepositoryMethod method, DerivedAction action, RepositoryEntities entities) {
        EntityResolution resolution = entities.of(method, Optional.empty());
        Optional<PersistentAttributes> attributes = Optional.of(resolution).filter(EntityResolution::isResolved)
                .map(found -> repository.entities().get(found.entity()))
                .map(declaration -> PersistentAttributes.of(declaration, repository.entities().values()));
        List<TypeSignature> ordinary = new ArrayList<>();
        List<TypeSignature> specials = new ArrayList<>();
        for (var parameter : method.parameters()) {
            TypeSignature type = entities.substituted(method, parameter.type());
            (LifecycleSignature.isSpecial(type) ? specials : ordinary).add(type);
        }
        String entity = attributes.isPresent() ? repository.entities().get(resolution.entity()).simpleName() : "";
        return new DerivedQuery(repository, method, DerivedMethodParser.parse(method.name(), action), entity,
                attributes.orElseGet(PersistentAttributes::unresolved), ordinary, specials);
    }
}
