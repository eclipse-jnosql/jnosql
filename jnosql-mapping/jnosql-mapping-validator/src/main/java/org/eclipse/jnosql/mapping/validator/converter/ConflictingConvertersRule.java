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
package org.eclipse.jnosql.mapping.validator.converter;

import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.model.ConverterCatalog;
import org.eclipse.jnosql.mapping.validator.model.ConverterDeclaration;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * CNV-004: two auto-applied converters for the same entity-side type are ambiguous. An explicit
 * {@code @Convert} on an attribute is a valid override and is not part of this check.
 */
final class ConflictingConvertersRule implements ValidationRule<ConverterCatalog> {

    static final String ID = "CNV-004";

    @Override
    public List<ValidationViolation> validate(ConverterCatalog catalog) {
        Map<String, List<ConverterDeclaration>> byType = catalog.autoApplied().stream()
                .filter(converter -> converter.entityType().isResolved())
                .collect(Collectors.groupingBy(converter -> converter.entityType().name(), TreeMap::new,
                        Collectors.toList()));
        return byType.values().stream().filter(group -> group.size() > 1).map(ConflictingConvertersRule::violation)
                .toList();
    }

    private static ValidationViolation violation(List<ConverterDeclaration> group) {
        List<ConverterDeclaration> sorted = group.stream()
                .sorted(Comparator.comparing(ConverterDeclaration::qualifiedName)).toList();
        String names = String.join(", ", sorted.stream().map(ConverterDeclaration::simpleName).toList());
        return new ValidationViolation(ID, sorted.getFirst().qualifiedName(), null,
                "Converters " + names + " are all auto-applied to the type "
                        + sorted.getFirst().entityType().simpleName() + ".",
                "Keep autoApply on one converter, or select the converter explicitly with @Convert.");
    }
}
