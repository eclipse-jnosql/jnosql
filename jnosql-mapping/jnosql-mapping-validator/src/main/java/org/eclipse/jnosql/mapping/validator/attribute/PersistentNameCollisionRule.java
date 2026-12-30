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
package org.eclipse.jnosql.mapping.validator.attribute;

import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.model.AttributeDeclaration;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * ATR-001: distinct logical properties of an entity must not resolve to the same effective persistent name.
 * Declarations of one property are counted once, and the effective name already applies the annotation values and
 * the property default. Identifiers that share a name are the multiple logical identifiers of ID-002.
 * Embedded attributes are not compared here, because their names depend on the embedding strategy and their
 * collisions belong to the embeddable rules, and discriminator collisions belong to the inheritance rules.
 */
final class PersistentNameCollisionRule implements ValidationRule<EntityDeclaration> {

    static final String ID = "ATR-001";

    @Override
    public List<ValidationViolation> validate(EntityDeclaration declaration) {
        if (!declaration.hasAttributeMapping()) {
            return List.of();
        }
        Map<String, AttributeDeclaration> byProperty = new LinkedHashMap<>();
        declaration.attributes().stream().filter(attribute -> !attribute.embedded())
                .forEach(attribute -> byProperty.putIfAbsent(attribute.property(), attribute));
        Map<String, List<String>> propertiesByName = new TreeMap<>();
        byProperty.values().forEach(attribute -> propertiesByName
                .computeIfAbsent(attribute.name(), name -> new ArrayList<>()).add(attribute.property()));
        Set<String> identifiers = byProperty.values().stream().filter(AttributeDeclaration::id)
                .map(AttributeDeclaration::property).collect(Collectors.toSet());
        return propertiesByName.entrySet().stream().filter(entry -> entry.getValue().size() > 1)
                .filter(entry -> !identifiers.containsAll(entry.getValue()))
                .map(entry -> violation(declaration, entry.getKey(), entry.getValue().stream().sorted().toList()))
                .toList();
    }

    private static ValidationViolation violation(EntityDeclaration declaration, String name,
                                                 List<String> properties) {
        String listed = String.join(", ", properties.subList(0, properties.size() - 1))
                + " and " + properties.get(properties.size() - 1);
        return new ValidationViolation(ID, declaration.qualifiedName(), properties.get(0),
                (declaration.isEntity() ? "Entity " : "Embeddable ") + declaration.simpleName() + " declares multiple persistent properties mapped to "
                        + name + ": " + listed + ".",
                "Assign distinct persistent names.");
    }
}
