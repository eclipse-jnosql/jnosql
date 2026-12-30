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

import org.eclipse.jnosql.mapping.validator.query.AttributeResolution;

import java.util.List;

/**
 * {@code AUT-002}: a condition that names an attribute or path the targeted entity does not have. The identifier
 * expression is resolved through the effective identifier, and nothing is reported when the entity is not resolved.
 */
final class UnknownBindingAttributeRule extends AutomaticQueryRule {

    static final String ID = "AUT-002";

    UnknownBindingAttributeRule() {
        super(ID);
    }

    @Override
    List<Finding> inspect(AutomaticQuery query) {
        return query.conditions().stream()
                .filter(binding -> !binding.identifier() && query.resolve(binding)
                        .filter(resolution -> resolution.status() == AttributeResolution.Status.UNKNOWN).isPresent())
                .map(binding -> new Finding("binds the parameter '" + binding.parameter().name() + "' to the attribute '"
                        + binding.name().orElse("") + "', which " + query.entityName() + " does not declare",
                        "Use an existing attribute or embedded path of " + query.entityName() + " in @By."))
                .toList();
    }
}
