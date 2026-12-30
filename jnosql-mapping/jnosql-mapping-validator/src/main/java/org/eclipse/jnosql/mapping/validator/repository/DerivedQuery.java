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

import java.util.List;

/**
 * A repository method derived from its name: what the method name parser understood, the persistent attributes of the
 * entity the method targets, and the method parameters with their generic types substituted, separated into the
 * ordinary parameters that bind comparison operands and the special parameters that never do. The attributes are
 * unresolved when the entity could not be determined, so the rules defer.
 *
 * @param repository the repository that declares the method
 * @param method     the method
 * @param parsed     the parsed method name
 * @param entity     the simple name of the targeted entity, or an empty string when it is not resolved
 * @param attributes the persistent attributes of the entity
 * @param ordinary   the types of the parameters that bind operands, in declaration order
 * @param specials   the special parameters
 */
record DerivedQuery(RepositoryDeclaration repository, RepositoryMethod method, DerivedMethod parsed, String entity,
                    PersistentAttributes attributes, List<TypeSignature> ordinary, List<TypeSignature> specials) {

    String entityName() {
        return entity.isEmpty() ? "the entity" : entity;
    }
}
