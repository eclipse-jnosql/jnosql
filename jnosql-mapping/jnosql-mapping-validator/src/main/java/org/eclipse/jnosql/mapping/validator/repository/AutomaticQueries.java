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
 * Selects the automatic queries of a repository and prepares what their rules share: the entity, resolved by the entity
 * inference rather than here, its persistent attributes, and the condition and special parameters with their generic
 * types substituted. A deletion with entity parameters is a lifecycle deletion, not an automatic query, and a method
 * with several operation annotations is left to the conflicting operation rule.
 */
final class AutomaticQueries {

    private AutomaticQueries() {
    }

    static List<AutomaticQuery> of(RepositoryDeclaration repository) {
        RepositoryEntities entities = RepositoryEntities.of(repository);
        return repository.methods().stream()
                .filter(method -> isAutomatic(repository, method, entities))
                .map(method -> query(repository, method, entities))
                .toList();
    }

    private static boolean isAutomatic(RepositoryDeclaration repository, RepositoryMethod method, RepositoryEntities entities) {
        List<OperationAnnotation> operations = OperationAnnotation.declaredOn(method);
        if (operations.size() != 1) {
            return false;
        }
        return switch (operations.get(0)) {
            case FIND -> RepositoryMethodClassifier.classify(repository, method) == RepositoryMethodKind.PARAMETER_BASED;
            case DELETE -> RepositoryMethodClassifier.classify(repository, method) == RepositoryMethodKind.LIFECYCLE
                    && entities.signature(method).deletion() == LifecycleSignature.Deletion.PARAMETER_BASED;
            default -> false;
        };
    }

    private static AutomaticQuery query(RepositoryDeclaration repository, RepositoryMethod method, RepositoryEntities entities) {
        EntityResolution resolution = entities.of(method, Optional.empty());
        Optional<PersistentAttributes> attributes = Optional.of(resolution).filter(EntityResolution::isResolved)
                .map(found -> repository.entities().get(found.entity()))
                .map(declaration -> PersistentAttributes.of(declaration, repository.entities().values()));
        List<TypeSignature> types = method.parameters().stream().map(parameter -> entities.substituted(method, parameter.type())).toList();
        List<ConditionBinding> conditions = new ArrayList<>();
        List<TypeSignature> specials = new ArrayList<>();
        for (int index = 0; index < types.size(); index++) {
            if (LifecycleSignature.isSpecial(types.get(index))) {
                specials.add(types.get(index));
            } else {
                conditions.add(new ConditionBinding(method.parameters().get(index), types.get(index)));
            }
        }
        boolean find = OperationAnnotation.effectiveOn(method).filter(OperationAnnotation.FIND::equals).isPresent();
        return new AutomaticQuery(repository, method, find, resolution.isResolved() ? resolution.entity() : "",
                attributes.orElseGet(PersistentAttributes::unresolved), conditions, specials);
    }
}
