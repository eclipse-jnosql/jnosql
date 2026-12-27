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
import org.eclipse.jnosql.mapping.validator.query.AttributeResolution;
import org.eclipse.jnosql.mapping.validator.query.PersistentAttributes;

import java.util.List;
import java.util.Optional;

/**
 * A repository method whose conditions come from its parameters, which is a {@code @Find} method or a condition-based
 * {@code @Delete}: the ordinary condition parameters, the special parameters, and the persistent attributes of the entity
 * the method targets. The attributes are unresolved when the entity could not be determined, so the rules defer.
 *
 * @param repository the repository that declares the method
 * @param method     the method
 * @param find       whether the operation is {@code @Find}, rather than a deletion
 * @param entity     the qualified name of the targeted entity, or an empty string when it is not resolved
 * @param attributes the persistent attributes of the entity
 * @param conditions the ordinary condition parameters
 * @param specials   the special parameters, which are never persistent attributes
 */
record AutomaticQuery(RepositoryDeclaration repository, RepositoryMethod method, boolean find, String entity,
                      PersistentAttributes attributes, List<ConditionBinding> conditions, List<TypeSignature> specials) {

    /**
     * Resolves the attribute a condition names. An identifier binding resolves to the effective identifier, which is
     * absent when the entity has none or several.
     */
    Optional<AttributeResolution> resolve(ConditionBinding binding) {
        if (binding.identifier()) {
            return attributes.identifier();
        }
        return binding.name().map(attributes::resolve);
    }

    String entityName() {
        return entity.substring(entity.lastIndexOf('.') + 1);
    }
}
