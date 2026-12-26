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
package org.eclipse.jnosql.mapping.reflection;

import org.eclipse.jnosql.mapping.metadata.EntityMetadata;
import org.eclipse.jnosql.mapping.metadata.MetadataException;
import org.eclipse.jnosql.mapping.reflection.entities.Person;
import org.eclipse.jnosql.mapping.reflection.entities.Vendor;
import org.eclipse.jnosql.mapping.validator.config.ValidationMode;
import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationEngine;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("EntityValidator")
class EntityValidatorTest {

    private static final Logger LOGGER = Logger.getLogger(EntityValidator.class.getName());

    private final EntityMetadata person = new ReflectionClassConverter().apply(Person.class);
    private final EntityMetadata vendor = new ReflectionClassConverter().apply(Vendor.class);
    private final AtomicInteger executions = new AtomicInteger();
    private final List<String> warnings = new ArrayList<>();
    private final Handler handler = new Handler() {
        @Override
        public void publish(LogRecord record) {
            warnings.add(record.getMessage());
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    };

    private final ValidationRule<EntityMetadata> rejectsEveryEntity = entity -> {
        executions.incrementAndGet();
        return List.of(ValidationViolation.of("TS-001", entity.simpleName(), entity.simpleName() + " is rejected.",
                "Fix it."));
    };

    private final ValidationRule<EntityMetadata> acceptsEveryEntity = entity -> {
        executions.incrementAndGet();
        return List.of();
    };

    @BeforeEach
    void addHandler() {
        LOGGER.addHandler(handler);
    }

    @AfterEach
    void removeHandler() {
        LOGGER.removeHandler(handler);
    }

    private EntityValidator validator(ValidationMode mode, ValidationRule<EntityMetadata> rule) {
        return new EntityValidator(ValidationEngine.of(mode, List.of(rule)));
    }

    @Test
    @DisplayName("Should neither throw nor log when the metadata is valid")
    void shouldBeSilentWhenValid() {
        validator(ValidationMode.ERROR, acceptsEveryEntity).validate(person);
        validator(ValidationMode.WARN, acceptsEveryEntity).validate(person);

        assertThat(executions).hasValue(2);
        assertThat(warnings).isEmpty();
    }

    @Test
    @DisplayName("Should reject invalid metadata with a mapping exception when ERROR")
    void shouldRejectWhenError() {
        assertThatThrownBy(() -> validator(ValidationMode.ERROR, rejectsEveryEntity).validate(person))
                .isInstanceOf(MetadataException.class)
                .hasMessageContaining("[JNoSQL TS-001] Person is rejected. Fix it.");
        assertThat(warnings).isEmpty();
    }

    @Test
    @DisplayName("Should log each violation without rejecting the metadata when WARN")
    void shouldWarnWhenWarn() {
        validator(ValidationMode.WARN, rejectsEveryEntity).validate(person);

        assertThat(warnings).containsExactly("[JNoSQL TS-001] Person is rejected. Fix it.");
    }

    @Test
    @DisplayName("Should skip the rules and the metadata traversal when OFF")
    void shouldSkipEverythingWhenOff() {
        var traversed = new AtomicInteger();
        var validator = validator(ValidationMode.OFF, rejectsEveryEntity);

        validator.validate(person);
        validator.validate(() -> {
            traversed.incrementAndGet();
            return List.of(person);
        });

        assertThat(validator.isEnabled()).isFalse();
        assertThat(executions).hasValue(0);
        assertThat(traversed).hasValue(0);
        assertThat(warnings).isEmpty();
    }

    @Test
    @DisplayName("Should report the violations of all entities in a single exception")
    void shouldReportAllEntitiesTogether() {
        var validator = validator(ValidationMode.ERROR, rejectsEveryEntity);

        assertThatThrownBy(() -> validator.validate(() -> List.of(vendor, person)))
                .isInstanceOf(MetadataException.class)
                .hasMessageContaining("Person is rejected.")
                .hasMessageContaining("Vendor is rejected.");
    }
}
