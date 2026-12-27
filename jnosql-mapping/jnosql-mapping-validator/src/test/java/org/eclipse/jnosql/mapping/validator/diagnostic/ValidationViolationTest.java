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
package org.eclipse.jnosql.mapping.validator.diagnostic;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ValidationViolation")
class ValidationViolationTest {

    @Test
    @DisplayName("Should render the message with the rule identifier, description and recommendation")
    void shouldRenderMessage() {
        var violation = new ValidationViolation("ID-002", "Customer", "legacyId",
                "Customer declares multiple logical identifiers: id and legacyId.",
                "Retain a single effective identifier.");

        assertThat(violation.message()).isEqualTo("[JNoSQL ID-002] Customer declares multiple logical identifiers: "
                + "id and legacyId. Retain a single effective identifier.");
    }

    @Test
    @DisplayName("Should allow a violation without member")
    void shouldAllowViolationWithoutMember() {
        var violation = ValidationViolation.of("EN-001", "Product", "No attributes.", "Add one.");

        assertThat(violation.member()).isNull();
    }

    @Test
    @DisplayName("Should reject missing or blank components")
    void shouldRejectInvalidComponents() {
        assertThatThrownBy(() -> ValidationViolation.of(null, "S", "d", "r")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ValidationViolation.of("R", null, "d", "r")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ValidationViolation.of("R", "S", null, "r")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ValidationViolation.of("R", "S", "d", null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ValidationViolation.of(" ", "S", "d", "r")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ValidationViolation.of("R", "S", " ", "r")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ValidationViolation.of("R", "S", "d", " ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Should order by rule, subject, member, description and recommendation")
    void shouldOrderDeterministically() {
        var last = new ValidationViolation("ID-002", "Customer", "b", "d", "r");
        var withoutMember = ValidationViolation.of("ID-002", "Customer", "d", "r");
        var middle = new ValidationViolation("ID-002", "Customer", "a", "d", "r");
        var otherSubject = new ValidationViolation("ID-002", "Order", "a", "d", "r");
        var firstRule = ValidationViolation.of("CT-001", "Zed", "d", "r");

        List<ValidationViolation> sorted = new ArrayList<>(List.of(otherSubject, last, firstRule, middle, withoutMember));
        sorted.sort(null);

        assertThat(sorted).containsExactly(firstRule, withoutMember, middle, last, otherSubject);
    }
}
