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
package org.eclipse.jnosql.mapping.core.validation;

import jakarta.data.exceptions.MappingException;
import org.eclipse.jnosql.communication.Settings;
import org.eclipse.jnosql.mapping.validator.config.ValidationMode;
import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PersistenceValidationTest {

    private static final String MODE = "jnosql.mapping.validation.mode";
    private static final ValidationViolation VIOLATION = ValidationViolation.of("ID-002", "Customer", "Two ids.", "Retain one identifier.");

    private static PersistenceValidation with(ValidationMode mode, AtomicInteger calls) {
        return new PersistenceValidation(mode, classes -> {
            calls.incrementAndGet();
            return List.of(VIOLATION);
        });
    }

    @Test
    @DisplayName("should reject an invalid mapping in ERROR mode listing every diagnostic")
    void shouldRejectInError() {
        assertThatThrownBy(() -> with(ValidationMode.ERROR, new AtomicInteger()).validate(List.of(Object.class)))
                .isInstanceOf(MappingException.class)
                .hasMessageContaining("[JNoSQL ID-002] Two ids. Retain one identifier.")
                .hasMessageContaining(MODE);
    }

    @Test
    @DisplayName("should only warn in WARN mode")
    void shouldWarn() {
        AtomicInteger calls = new AtomicInteger();
        assertThatCode(() -> with(ValidationMode.WARN, calls).validate(List.of(Object.class))).doesNotThrowAnyException();
        assertThat(calls).hasValue(1);
    }

    @Test
    @DisplayName("should not run any rule in OFF mode")
    void shouldSkipWhenOff() {
        AtomicInteger calls = new AtomicInteger();
        with(ValidationMode.OFF, calls).validate(List.of(Object.class));
        assertThat(calls).hasValue(0);
    }

    @Test
    @DisplayName("should default to ERROR when the mode is not configured")
    void shouldDefaultToError() {
        assertThatCode(() -> PersistenceValidation.of(Settings.settings()).validate(List.of(String.class))).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("should reject an unknown mode")
    void shouldRejectUnknownMode() {
        Settings settings = Settings.builder().put(MODE, "LOUD").build();
        assertThatThrownBy(() -> PersistenceValidation.of(settings)).isInstanceOf(MappingException.class).hasMessageContaining(MODE);
    }

    @Test
    @DisplayName("should reject an invalid repository in ERROR mode")
    void shouldRejectInvalidRepositoryInError() {
        AtomicInteger calls = new AtomicInteger();
        PersistenceValidation validation = new PersistenceValidation(ValidationMode.ERROR, classes -> List.of(), repositories -> {
            calls.incrementAndGet();
            return List.of(VIOLATION);
        });
        assertThatThrownBy(() -> validation.validateRepositories(() -> List.of(Object.class)))
                .isInstanceOf(MappingException.class)
                .hasMessageContaining("Invalid repository declaration")
                .hasMessageContaining("[JNoSQL ID-002]")
                .hasMessageContaining(MODE);
        assertThat(calls).hasValue(1);
    }

    @Test
    @DisplayName("should only warn about an invalid repository in WARN mode")
    void shouldWarnAboutRepository() {
        PersistenceValidation validation = new PersistenceValidation(ValidationMode.WARN, classes -> List.of(), repositories -> List.of(VIOLATION));
        assertThatCode(() -> validation.validateRepositories(() -> List.of(Object.class))).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("should not discover or validate repositories in OFF mode")
    void shouldNotDiscoverWhenOff() {
        AtomicInteger discovered = new AtomicInteger();
        AtomicInteger validated = new AtomicInteger();
        PersistenceValidation validation = new PersistenceValidation(ValidationMode.OFF, classes -> List.of(), repositories -> {
            validated.incrementAndGet();
            return List.of(VIOLATION);
        });
        validation.validateRepositories(() -> {
            discovered.incrementAndGet();
            return List.of();
        });
        assertThat(discovered).hasValue(0);
        assertThat(validated).hasValue(0);
    }

    @Test
    @DisplayName("should accept the repositories of a valid application and run once per call")
    void shouldAcceptValidRepositories() {
        AtomicInteger discovered = new AtomicInteger();
        PersistenceValidation validation = PersistenceValidation.of(Settings.settings());
        assertThatCode(() -> validation.validateRepositories(() -> {
            discovered.incrementAndGet();
            return List.of();
        })).doesNotThrowAnyException();
        assertThat(discovered).hasValue(1);
    }
}
