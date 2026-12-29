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
package org.eclipse.jnosql.mapping.validator.invocation;

import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.invocation.MethodContract.Role;

import java.util.List;
import java.util.Optional;

/**
 * Reports a persistent attribute name passed to a fluent method that the entity established by the chain does not
 * declare. It depends on the {@link Role#ATTRIBUTE_NAME} role, not on the builder types, so any fluent API that
 * registers its contracts is validated. A name or an entity that is not statically known is never reported.
 */
final class FluentAttributeRule implements ValidationRule<QueryInvocation> {

    static final String ID = "QRY-003";

    @Override
    public List<ValidationViolation> validate(QueryInvocation invocation) {
        if (invocation.role() != Role.ATTRIBUTE_NAME) {
            return List.of();
        }
        Optional<String> name = invocation.argument().value();
        return invocation.entity().value().flatMap(entity -> name
                .filter(attribute -> entity.refutes(attribute))
                .map(attribute -> new ValidationViolation(ID, invocation.subject(), attribute,
                        "The fluent query refers to '" + attribute + "', which is not a persistent attribute of "
                                + entity.entity().simpleName() + ".",
                        "Use the Java name of an existing attribute, such as one declared by the entity or its embeddables.")))
                .stream().toList();
    }
}
