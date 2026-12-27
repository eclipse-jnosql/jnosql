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
package org.eclipse.jnosql.mapping.validator.query;

import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;

import java.util.List;

/**
 * Reports a query condition on a name that is neither a persistent property nor a storage name of the entity, which is
 * almost always a typo. A name whose metadata is incomplete, such as an embeddable that is not known, is not reported.
 */
final class UnknownQueryAttributeRule implements ValidationRule<QueryTarget> {

    static final String ID = "QRY-001";

    @Override
    public List<ValidationViolation> validate(QueryTarget target) {
        return target.conditions().stream()
                .map(QueryCondition::attribute)
                .distinct()
                .filter(name -> target.attributes().resolve(name).status() == AttributeResolution.Status.UNKNOWN)
                .map(name -> new ValidationViolation(ID, target.subject(), name,
                        "The query refers to '" + name + "', which is not a persistent attribute of the entity.",
                        "Use the Java name of an existing attribute, such as one declared by the entity or its embeddables."))
                .toList();
    }
}
