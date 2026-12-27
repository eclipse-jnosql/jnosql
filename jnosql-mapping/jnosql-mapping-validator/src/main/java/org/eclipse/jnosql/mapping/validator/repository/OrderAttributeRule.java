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

import org.eclipse.jnosql.mapping.validator.model.AnnotationDeclaration;
import org.eclipse.jnosql.mapping.validator.query.AttributeResolution;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * {@code MOD-001}: a static {@code @OrderBy} that names no attribute, or an attribute the targeted entity does not have.
 * Repeated annotations are inspected in declaration order and an attribute is reported once. The attribute is resolved by
 * the shared query semantics, so Java property names, storage names and nested paths are accepted.
 */
final class OrderAttributeRule extends ModifierRule {

    static final String ID = "MOD-001";

    OrderAttributeRule() {
        super(ID);
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(ModifiedMethod method) {
        if (!method.operation().modifiable()) {
            return List.of();
        }
        List<AutomaticQueryRule.Finding> findings = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (AnnotationDeclaration ordering : method.orderings()) {
            String attribute = ordering.value("value").orElse("");
            if (attribute.isBlank()) {
                findings.add(new AutomaticQueryRule.Finding("declares @OrderBy without an attribute", "Name the attribute to order by."));
            } else if (seen.add(attribute) && method.attributes().resolve(attribute).status() == AttributeResolution.Status.UNKNOWN) {
                findings.add(new AutomaticQueryRule.Finding("orders by the attribute '" + attribute + "', which " + method.entityName()
                        + " does not declare", "Order by an existing attribute of " + method.entityName() + "."));
            }
        }
        return findings;
    }
}
