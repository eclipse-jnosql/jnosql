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
import org.eclipse.jnosql.mapping.validator.model.ConstructorDeclaration;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.eclipse.jnosql.mapping.validator.model.ParameterDeclaration;
import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("MissingIdentifierRule and LogicalIdentifiers")
class MissingIdentifierRuleTest {

    private static final TypeDescriptor STRING = TypeDescriptor.of("java.lang.String");

    private static EntityDeclaration entity(boolean abstractType, List<AttributeDeclaration> attributes,
                                            List<ParameterDeclaration> parameters) {
        return new EntityDeclaration("app.Product", "Product", "a class", true, false, false, abstractType,
                false, false, false, attributes, List.of(),
                parameters.isEmpty() ? List.of() : List.of(new ConstructorDeclaration("Product()", parameters)));
    }

    private static AttributeDeclaration attribute(String name, boolean id) {
        return new AttributeDeclaration(name, name, STRING, id, "", "", null);
    }

    @Test
    @DisplayName("Should report ID-001 when a required identifier is missing")
    void shouldReportMissingIdentifier() {
        var rule = new MissingIdentifierRule(declaration -> true);
        var declaration = entity(false, List.of(attribute("name", false)),
                List.of());

        assertThat(rule.validate(declaration)).singleElement()
                .satisfies(violation -> assertThat(violation.message()).isEqualTo(
                        "[JNoSQL ID-001] Entity Product has no effective identifier."
                                + " Declare or inherit a supported identifier mapping."));
    }

    @Test
    @DisplayName("Should not report when the identifier is not required, is inherited by an abstract type or exists")
    void shouldNotReportWhenNotApplicable() {
        var identified = entity(false, List.of(attribute("id", true)), List.of());
        var noId = entity(false, List.of(), List.of());

        assertThat(new MissingIdentifierRule(declaration -> true).validate(identified)).isEmpty();
        assertThat(new MissingIdentifierRule(declaration -> false).validate(noId)).isEmpty();
        assertThat(new MissingIdentifierRule(declaration -> true).validate(entity(true, List.of(), List.of())))
                .isEmpty();
    }

    @Test
    @DisplayName("Should resolve one effective identifier from the field, or from the constructor when no field exists")
    void shouldResolveEffectiveIdentifier() {
        var field = new AttributeDeclaration("id", "id", TypeDescriptor.of("java.lang.Long"), true, "", "", null);
        var parameter = new ParameterDeclaration("id", "id", TypeDescriptor.of("java.lang.Long"), true, true, false);

        assertThat(LogicalIdentifiers.of(entity(false, List.of(field), List.of(parameter))).effective())
                .hasValueSatisfying(identifier -> assertThat(identifier.bound()).isTrue());
        assertThat(LogicalIdentifiers.of(entity(false, List.of(), List.of(parameter))).effective())
                .hasValueSatisfying(identifier -> assertThat(identifier.type().name()).isEqualTo("java.lang.Long"));
        assertThat(LogicalIdentifiers.of(entity(false, List.of(), List.of())).effective()).isEmpty();
    }
}
