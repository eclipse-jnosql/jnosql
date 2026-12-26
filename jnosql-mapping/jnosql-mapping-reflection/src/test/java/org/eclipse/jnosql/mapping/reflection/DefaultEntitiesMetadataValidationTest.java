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
import org.eclipse.jnosql.mapping.metadata.GroupEntityMetadata;
import org.eclipse.jnosql.mapping.metadata.MetadataException;
import org.eclipse.jnosql.mapping.metadata.ProjectionMetadata;
import org.eclipse.jnosql.mapping.reflection.entities.NoConstructorEntity;
import org.eclipse.jnosql.mapping.reflection.entities.Person;
import org.eclipse.jnosql.mapping.reflection.entities.Vendor;
import org.eclipse.jnosql.mapping.validator.config.ValidationMode;
import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationEngine;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("DefaultEntitiesMetadata validation lifecycle")
class DefaultEntitiesMetadataValidationTest {

    private final AtomicInteger executions = new AtomicInteger();

    private final ValidationRule<EntityMetadata> rejectsPerson = entity -> {
        executions.incrementAndGet();
        return entity.type().equals(Person.class)
                ? List.of(ValidationViolation.of("TS-001", "Person", "Person is rejected.", "Fix it."))
                : List.of();
    };

    private static GroupEntityMetadata discovered(EntityMetadata... entities) {
        Map<Class<?>, EntityMetadata> classes = new java.util.LinkedHashMap<>();
        for (EntityMetadata entity : entities) {
            classes.put(entity.type(), entity);
        }
        return new GroupEntityMetadata() {
            @Override
            public Map<String, EntityMetadata> mappings() {
                return Map.of();
            }

            @Override
            public Map<Class<?>, EntityMetadata> classes() {
                return classes;
            }

            @Override
            public Map<Class<?>, ProjectionMetadata> projections() {
                return Map.of();
            }
        };
    }

    private DefaultEntitiesMetadata registry(ValidationMode mode, EntityMetadata... entities) {
        var validator = new EntityValidator(ValidationEngine.of(mode, List.of(rejectsPerson)));
        var registry = new DefaultEntitiesMetadata(discovered(entities), validator);
        registry.init();
        return registry;
    }

    @Test
    @DisplayName("Should not publish metadata rejected on first access when ERROR")
    void shouldNotPublishRejectedMetadata() {
        var registry = registry(ValidationMode.ERROR);

        assertThatThrownBy(() -> registry.get(Person.class))
                .isInstanceOf(MetadataException.class)
                .hasMessageContaining("[JNoSQL TS-001] Person is rejected. Fix it.");

        assertThat(registry.findBySimpleName("Person")).isEmpty();
        assertThat(registry.findByClassName(Person.class.getName())).isEmpty();
        assertThat(registry.findByMappingName("Person")).isEmpty();
        assertThat(registry.toString()).contains("classes={}");
    }

    @Test
    @DisplayName("Should not publish discovered metadata when any of it is rejected when ERROR")
    void shouldRejectDiscoveredMetadata() {
        var converter = new ReflectionClassConverter();
        var validator = new EntityValidator(ValidationEngine.of(ValidationMode.ERROR, List.of(rejectsPerson)));
        var registry = new DefaultEntitiesMetadata(
                discovered(converter.apply(Vendor.class), converter.apply(Person.class)), validator);

        assertThatThrownBy(registry::init).isInstanceOf(MetadataException.class);

        assertThat(registry.findByClassName(Vendor.class.getName())).isEmpty();
        assertThat(registry.toString()).contains("classes={}");
    }

    @Test
    @DisplayName("Should publish metadata of valid mappings without reporting")
    void shouldPublishValidMetadata() {
        var registry = registry(ValidationMode.ERROR);

        assertThat(registry.get(Vendor.class).type()).isEqualTo(Vendor.class);
        assertThat(registry.findByClassName(Vendor.class.getName())).isPresent();
    }

    @Test
    @DisplayName("Should publish rejected metadata when WARN")
    void shouldPublishWhenWarn() {
        var registry = registry(ValidationMode.WARN);

        assertThat(registry.get(Person.class).type()).isEqualTo(Person.class);
        assertThat(registry.findByClassName(Person.class.getName())).isPresent();
    }

    @Test
    @DisplayName("Should not execute any rule when OFF")
    void shouldNotExecuteRulesWhenOff() {
        var registry = registry(ValidationMode.OFF, new ReflectionClassConverter().apply(Person.class));

        assertThat(registry.get(Person.class).type()).isEqualTo(Person.class);
        assertThat(executions).hasValue(0);
    }

    @ParameterizedTest
    @EnumSource(value = ValidationMode.class)
    @DisplayName("Should keep failing for mappings that cannot be processed in every mode")
    void shouldKeepMandatoryFailures(ValidationMode mode) {
        var registry = registry(mode);

        assertThatThrownBy(() -> registry.get(NoConstructorEntity.class))
                .isInstanceOf(ConstructorException.class);
        assertThat(executions).hasValue(0);
    }

    @Test
    @DisplayName("Should validate unchanged metadata only once")
    void shouldValidateOnlyOnce() {
        var registry = registry(ValidationMode.ERROR);

        var first = registry.get(Vendor.class);
        var second = registry.get(Vendor.class);

        assertThat(second).isSameAs(first);
        assertThat(executions).hasValue(1);
    }

    @Test
    @DisplayName("Should validate once under concurrent access")
    void shouldValidateOnceConcurrently() throws Exception {
        var registry = registry(ValidationMode.ERROR);
        int threads = 16;
        var start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
            List<Future<EntityMetadata>> futures = new java.util.ArrayList<>();
            for (int index = 0; index < threads; index++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return registry.get(Vendor.class);
                }));
            }
            start.countDown();
            var first = futures.getFirst().get();
            for (Future<EntityMetadata> future : futures) {
                assertThat(future.get()).isSameAs(first);
            }
        }

        assertThat(executions).hasValue(1);
    }
}
