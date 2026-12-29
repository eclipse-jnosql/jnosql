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
import org.eclipse.jnosql.mapping.validator.query.QueryStatementChecks;

import java.util.List;

/**
 * Reports the attributes a template query refers to that the entity it names does not declare. An entity that cannot be
 * resolved is never reported.
 */
final class TemplateQueryAttributeRule implements ValidationRule<QueryInvocation> {

    static final String ID = "QRY-003";

    @Override
    public List<ValidationViolation> validate(QueryInvocation invocation) {
        return TemplateQuery.of(invocation).filter(query -> query.statement().valid())
                .flatMap(query -> query.entity().map(entity -> QueryStatementChecks
                        .unknownAttributes(query.statement(), entity.attributes()).stream().filter(entity::refutes)
                        .map(name -> new ValidationViolation(ID, invocation.subject(), name,
                                "The query refers to '" + name + "', which is not a persistent attribute of "
                                        + entity.entity().simpleName() + ".",
                                "Use the Java name of an existing attribute, such as one declared by the entity or its embeddables."))
                        .toList()))
                .orElse(List.of());
    }
}
