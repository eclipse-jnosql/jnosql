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
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;
import org.eclipse.jnosql.mapping.validator.query.AttributeResolution;
import org.eclipse.jnosql.mapping.validator.query.QueryCompatibility;
import org.eclipse.jnosql.mapping.validator.query.TypeCompatibility;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * {@code MOD-004}: a {@code @Select} that names an attribute the targeted entity does not have, selects the same
 * attribute twice, or selects a single attribute whose type does not fit the elements the method returns. Types that
 * cannot be resolved, and results that are not scalar, are not judged.
 */
final class SelectionAttributeRule extends ModifierRule {

    static final String ID = "MOD-004";

    SelectionAttributeRule() {
        super(ID);
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(ModifiedMethod method) {
        if (!method.operation().modifiable()) {
            return List.of();
        }
        List<AutomaticQueryRule.Finding> findings = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        List<AttributeResolution> resolved = new ArrayList<>();
        for (AnnotationDeclaration selection : method.selections()) {
            String name = selection.value("value").orElse("");
            if (name.isBlank()) {
                continue;
            }
            AttributeResolution attribute = method.attributes().resolve(name);
            if (seen.add(name)) {
                if (attribute.status() == AttributeResolution.Status.UNKNOWN) {
                    findings.add(new AutomaticQueryRule.Finding("selects the attribute '" + name + "', which " + method.entityName()
                            + " does not declare", "Select an existing attribute of " + method.entityName() + "."));
                } else if (attribute.found()) {
                    resolved.add(attribute);
                }
            } else {
                findings.add(new AutomaticQueryRule.Finding("selects the attribute '" + name + "' more than once", "Select each attribute once."));
            }
        }
        if (findings.isEmpty() && method.selections().size() == 1 && resolved.size() == 1) {
            incompatible(method, resolved.get(0)).ifPresent(findings::add);
        }
        return findings;
    }

    private static java.util.Optional<AutomaticQueryRule.Finding> incompatible(ModifiedMethod method, AttributeResolution attribute) {
        TypeSignature element = method.element();
        boolean scalar = element.type().isResolved() && !element.type().isCollectionOrMap() && !method.repository().entities().containsKey(element.type().name())
                && !"java.lang.Object".equals(element.type().name());
        if (!scalar || attribute.type() == null || attribute.converted()
                || TypeCompatibility.scalar(attribute.type(), element) != QueryCompatibility.INCOMPATIBLE) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.of(new AutomaticQueryRule.Finding("selects '" + attribute.name() + "' of type " + attribute.type().simpleName()
                + ", but returns " + element.displayName(), "Return " + attribute.type().simpleName() + " or select a compatible attribute."));
    }
}
