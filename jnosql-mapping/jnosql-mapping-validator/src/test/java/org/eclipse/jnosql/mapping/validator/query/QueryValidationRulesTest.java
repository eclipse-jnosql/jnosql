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

import org.eclipse.jnosql.mapping.validator.config.ValidationMode;
import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationEngine;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.jnosql.mapping.validator.query.QueryFixtures.*;

@DisplayName("Query validation rules")
class QueryValidationRulesTest {

    private static final String SUBJECT = "PersonRepository.find";

    private static QueryTarget target(QueryCondition... conditions) {
        return QueryTarget.of(SUBJECT, person(), known(), List.of(conditions));
    }

    private static List<ValidationViolation> run(ValidationMode mode, QueryTarget target) {
        return ValidationEngine.of(mode, QueryValidationRules.rules()).validate(target).violations();
    }

    @Test
    @DisplayName("should accept a query on existing attributes with compatible operands")
    void shouldAcceptValidQuery() {
        var target = target(
                QueryCondition.of("age", QueryOperation.ORDERED, QueryOperand.value(signature(INTEGER))),
                QueryCondition.of("addressCity", QueryOperation.TEXT, QueryOperand.value(signature(STRING))),
                QueryCondition.of("id", QueryOperation.EQUALITY, QueryOperand.value(signature(LONG))),
                QueryCondition.of("person_name", QueryOperation.EQUALITY, QueryOperand.value(signature(STRING))));

        assertThat(run(ValidationMode.ERROR, target)).isEmpty();
    }

    @Test
    @DisplayName("should report an unknown attribute once, with a stable identifier")
    void shouldReportUnknownAttribute() {
        var target = target(
                QueryCondition.of("agee", QueryOperation.EQUALITY, QueryOperand.value(signature(INTEGER))),
                QueryCondition.of("agee", QueryOperation.NULL_CHECK));

        assertThat(run(ValidationMode.ERROR, target)).singleElement().satisfies(violation -> {
            assertThat(violation.ruleId()).isEqualTo("QRY-003");
            assertThat(violation.subject()).isEqualTo(SUBJECT);
            assertThat(violation.member()).isEqualTo("agee");
        });
    }

    @Test
    @DisplayName("should report an incompatible operand with a stable identifier")
    void shouldReportIncompatibleOperand() {
        var target = target(QueryCondition.of("age", QueryOperation.EQUALITY, QueryOperand.value(signature(STRING))));

        assertThat(run(ValidationMode.ERROR, target)).singleElement().satisfies(violation -> {
            assertThat(violation.ruleId()).isEqualTo("QRY-006");
            assertThat(violation.member()).isEqualTo("age");
        });
    }

    @Test
    @DisplayName("should aggregate independent violations in a deterministic order")
    void shouldAggregateViolations() {
        var target = target(
                QueryCondition.of("age", QueryOperation.EQUALITY, QueryOperand.value(signature(STRING))),
                QueryCondition.of("agee", QueryOperation.NULL_CHECK));

        assertThat(run(ValidationMode.ERROR, target)).extracting(ValidationViolation::ruleId).containsExactly("QRY-003", "QRY-006");
    }

    @Test
    @DisplayName("should not report anything when the entity is unresolved")
    void shouldDeferWhenEntityIsUnresolved() {
        var target = QueryTarget.of(SUBJECT, null, List.of(), List.of(
                QueryCondition.of("anything", QueryOperation.EQUALITY, QueryOperand.value(signature(STRING)))));

        assertThat(run(ValidationMode.ERROR, target)).isEmpty();
    }

    @Test
    @DisplayName("should not evaluate the rules when validation is off")
    void shouldBypassWhenOff() {
        var engine = ValidationEngine.of(ValidationMode.OFF, QueryValidationRules.rules());

        assertThat(engine.isEnabled()).isFalse();
        assertThat(engine.validate(target(QueryCondition.of("agee", QueryOperation.NULL_CHECK))).isValid()).isTrue();
    }

    @Test
    @DisplayName("should keep the warn mode reporting the same violations")
    void shouldReportInWarnMode() {
        assertThat(run(ValidationMode.WARN, target(QueryCondition.of("agee", QueryOperation.NULL_CHECK)))).hasSize(1);
    }
}
