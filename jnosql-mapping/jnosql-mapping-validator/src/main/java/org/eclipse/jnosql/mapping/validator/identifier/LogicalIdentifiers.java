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
package org.eclipse.jnosql.mapping.validator.identifier;

import org.eclipse.jnosql.mapping.validator.model.AttributeDeclaration;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.eclipse.jnosql.mapping.validator.model.ParameterDeclaration;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.IntStream;

/**
 * Resolves the effective logical identifiers of an entity from its declaration, independent of repositories and queries.
 * <p>
 * Identifier fields, including inherited ones, are the identifiers: the several occurrences of the same
 * property (record component, generated field, canonical constructor parameter) are one identifier because
 * only the field is counted. Only when no identifier field exists do the identifier parameters of the selected
 * constructor define the identifiers, so that immutable classes are supported. The identifiers are sorted by
 * property name to keep diagnostics deterministic.
 * Internal implementation; not part of the supported API.
 */
public final class LogicalIdentifiers {

    private final List<LogicalIdentifier> identifiers;

    private LogicalIdentifiers(List<LogicalIdentifier> identifiers) {
        this.identifiers = identifiers;
    }

    /**
     * Resolves the identifiers.
     *
     * @param declaration the entity declaration
     * @return the resolved identifiers
     * @throws NullPointerException when the declaration is {@code null}
     */
    public static LogicalIdentifiers of(EntityDeclaration declaration) {
        Objects.requireNonNull(declaration, "declaration is required");
        Map<String, LogicalIdentifier> byProperty = new TreeMap<>();
        declaration.attributes().stream().filter(AttributeDeclaration::id)
                .map(LogicalIdentifiers::fromField)
                .forEach(id -> byProperty.putIfAbsent(id.property(), id));
        if (byProperty.isEmpty()) {
            List<ParameterDeclaration> parameters = declaration.constructorParameters();
            IntStream.range(0, parameters.size())
                    .filter(index -> parameters.get(index).id())
                    .mapToObj(index -> fromParameter(parameters.get(index), index))
                    .forEach(id -> byProperty.putIfAbsent(id.property(), id));
        }
        return new LogicalIdentifiers(List.copyOf(byProperty.values()));
    }

    private static LogicalIdentifier fromField(AttributeDeclaration field) {
        return new LogicalIdentifier(field.property(), field.name(), field.type(), true);
    }

    private static LogicalIdentifier fromParameter(ParameterDeclaration parameter, int index) {
        String property = parameter.isNamed() ? parameter.name() : "constructor parameter " + (index + 1);
        return new LogicalIdentifier(property, parameter.name(), parameter.type(), false);
    }


    /**
     * Returns the identifiers.
     *
     * @return the unmodifiable identifiers sorted by property
     */
    public List<LogicalIdentifier> all() {
        return identifiers;
    }

    /**
     * Indicates whether the entity has no identifier.
     *
     * @return {@code true} when there is none
     */
    public boolean isEmpty() {
        return identifiers.isEmpty();
    }

    /**
     * Indicates whether the entity has more than one distinct identifier.
     *
     * @return {@code true} when there are several
     */
    public boolean isAmbiguous() {
        return identifiers.size() > 1;
    }

    /**
     * Returns the effective identifier, which is only defined when exactly one logical identifier exists.
     * Future repository validation compares {@link LogicalIdentifier#type()} with the declared repository key.
     *
     * @return the single identifier, or empty when there are none or several
     */
    public Optional<LogicalIdentifier> effective() {
        return identifiers.size() == 1 ? Optional.of(identifiers.get(0)) : Optional.empty();
    }

    /**
     * Returns the property names joined for a diagnostic, such as {@code externalId and id}.
     *
     * @return the readable list of properties
     */
    public String describeProperties() {
        List<String> names = identifiers.stream()
                .map(LogicalIdentifier::property)
                .sorted(Comparator.naturalOrder())
                .toList();
        if (names.size() < 2) {
            return String.join("", names);
        }
        return String.join(", ", names.subList(0, names.size() - 1)) + " and " + names.get(names.size() - 1);
    }
}
