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
package org.eclipse.jnosql.mapping.validator.engine;

import org.eclipse.jnosql.mapping.validator.config.ValidationMode;
import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ValidationEngine")
class ValidationEngineTest {

    private record Subject(String name, boolean tagged, boolean sized) {
    }

    private static final ValidationRule<Subject> UNTAGGED = subject -> subject.tagged()
            ? List.of()
            : List.of(ValidationViolation.of("TG-001", subject.name(), subject.name() + " is not tagged.", "Tag it."));

    private static final ValidationRule<Subject> UNSIZED = subject -> subject.sized()
            ? List.of()
            : List.of(ValidationViolation.of("SZ-001", subject.name(), subject.name() + " has no size.", "Size it."));

    @Test
    @DisplayName("Should produce no violations for a valid context")
    void shouldProduceNoViolationsForValidContext() {
        var engine = ValidationEngine.of(ValidationMode.ERROR, List.of(UNTAGGED, UNSIZED));

        var result = engine.validate(new Subject("Product", true, true));

        assertThat(result.isValid()).isTrue();
        assertThat(result.violations()).isEmpty();
        assertThat(result.messages()).isEmpty();
    }

    @Test
    @DisplayName("Should aggregate the violations of independent rules")
    void shouldAggregateIndependentViolations() {
        var engine = ValidationEngine.of(ValidationMode.ERROR, List.of(UNSIZED, UNTAGGED));

        var result = engine.validate(new Subject("Product", false, false));

        assertThat(result.isValid()).isFalse();
        assertThat(result.messages()).containsExactly(
                "[JNoSQL SZ-001] Product has no size. Size it.",
                "[JNoSQL TG-001] Product is not tagged. Tag it.");
    }

    @Test
    @DisplayName("Should report only the rules that find a problem")
    void shouldReportOnlyFailingRules() {
        var engine = ValidationEngine.of(ValidationMode.WARN, List.of(UNTAGGED, UNSIZED));

        var result = engine.validate(new Subject("Product", true, false));

        assertThat(result.violations()).extracting(ValidationViolation::ruleId).containsExactly("SZ-001");
    }

    @Test
    @DisplayName("Should keep the same order regardless of the rule order")
    void shouldKeepDeterministicOrder() {
        var context = new Subject("Product", false, false);

        var forward = ValidationEngine.of(ValidationMode.ERROR, List.of(UNTAGGED, UNSIZED)).validate(context);
        var backward = ValidationEngine.of(ValidationMode.ERROR, List.of(UNSIZED, UNTAGGED)).validate(context);

        assertThat(forward).isEqualTo(backward);
        assertThat(forward.violations()).extracting(ValidationViolation::ruleId).containsExactly("SZ-001", "TG-001");
    }

    @Test
    @DisplayName("Should deduplicate the same violation found by different rules")
    void shouldDeduplicateViolations() {
        ValidationRule<Subject> first = subject -> List.of(ValidationViolation.of("TG-001", "Product", "d", "r"));
        ValidationRule<Subject> second = subject -> List.of(ValidationViolation.of("TG-001", "Product", "d", "r"),
                ValidationViolation.of("TG-001", "Order", "d", "r"));
        var engine = ValidationEngine.of(ValidationMode.ERROR, List.of(first, second));

        var result = engine.validate(new Subject("Product", false, false));

        assertThat(result.violations()).extracting(ValidationViolation::subject).containsExactly("Order", "Product");
    }

    @Test
    @DisplayName("Should bypass the rules and the context when OFF")
    void shouldBypassWhenOff() {
        var executions = new AtomicInteger();
        ValidationRule<Subject> counting = subject -> {
            executions.incrementAndGet();
            return List.of(ValidationViolation.of("TG-001", "Product", "d", "r"));
        };
        var engine = ValidationEngine.of(ValidationMode.OFF, List.of(counting));

        var result = engine.validate(null);

        assertThat(engine.isEnabled()).isFalse();
        assertThat(result.isValid()).isTrue();
        assertThat(executions).hasValue(0);
    }

    @Test
    @DisplayName("Should execute the rules for ERROR and WARN")
    void shouldExecuteRulesWhenEnabled() {
        var executions = new AtomicInteger();
        ValidationRule<Subject> counting = subject -> {
            executions.incrementAndGet();
            return List.of();
        };

        ValidationEngine.of(ValidationMode.ERROR, List.of(counting)).validate(new Subject("a", true, true));
        ValidationEngine.of(ValidationMode.WARN, List.of(counting)).validate(new Subject("a", true, true));

        assertThat(executions).hasValue(2);
    }

    @Test
    @DisplayName("Should reject missing arguments")
    void shouldRejectMissingArguments() {
        assertThatThrownBy(() -> ValidationEngine.of(null, List.<ValidationRule<Subject>>of()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ValidationEngine.<Subject>of(ValidationMode.ERROR, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ValidationEngine.of(ValidationMode.ERROR, List.<ValidationRule<Subject>>of()).validate(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("Should return an unmodifiable result")
    void shouldReturnUnmodifiableResult() {
        var result = ValidationEngine.of(ValidationMode.ERROR, List.of(UNTAGGED)).validate(new Subject("P", false, true));

        assertThatThrownBy(() -> result.violations().clear()).isInstanceOf(UnsupportedOperationException.class);
    }
}
