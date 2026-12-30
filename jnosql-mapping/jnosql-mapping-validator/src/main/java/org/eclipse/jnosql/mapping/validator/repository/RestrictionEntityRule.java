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

import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import java.util.List;

/**
 * {@code AUT-007}: a {@code Restriction<E>} parameter whose entity differs from the entity the method targets. A
 * restriction with an unresolved or non entity argument is not judged.
 */
final class RestrictionEntityRule extends AutomaticQueryRule {

    static final String ID = "AUT-007";

    RestrictionEntityRule() {
        super(ID);
    }

    @Override
    List<Finding> inspect(AutomaticQuery query) {
        EntityTypes types = new EntityTypes(query.repository().typeAnnotations());
        return query.specials().stream()
                .filter(special -> LifecycleSignature.RESTRICTION.equals(special.type().name()) && special.arguments().size() == 1)
                .map(special -> special.arguments().get(0))
                .filter(argument -> !query.entity().isEmpty() && types.kindOf(argument) == EntityTypes.Kind.ENTITY
                        && !argument.type().name().equals(query.entity()))
                .map(TypeSignature::displayName)
                .map(argument -> new Finding("declares a Restriction<" + argument + ">, but targets " + query.entityName(),
                        "Use Restriction<" + query.entityName() + ">."))
                .toList();
    }
}
