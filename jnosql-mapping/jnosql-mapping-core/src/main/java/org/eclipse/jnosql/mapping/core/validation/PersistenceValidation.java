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
import org.eclipse.jnosql.mapping.core.config.MappingConfigurations;
import org.eclipse.jnosql.mapping.validator.config.ValidationConfigurationException;
import org.eclipse.jnosql.mapping.validator.config.ValidationMode;
import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.runtime.RuntimeMappingValidator;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * Validates the mapped classes and repositories of an application with the configured {@link MappingConfigurations#VALIDATION_MODE}
 * and applies the reporting policy: {@code ERROR} rejects an invalid mapping with a {@link MappingException},
 * {@code WARN} logs each diagnostic and {@code OFF} skips the validation before any class is read.
 * The mode is resolved once, when the instance is created.
 */
public final class PersistenceValidation {

    private static final Logger LOGGER = Logger.getLogger(PersistenceValidation.class.getName());

    private final ValidationMode mode;
    private final Function<Collection<Class<?>>, List<ValidationViolation>> validator;
    private final Function<Collection<Class<?>>, List<ValidationViolation>> repositoryValidator;

    PersistenceValidation(ValidationMode mode, Function<Collection<Class<?>>, List<ValidationViolation>> validator) {
        this(mode, validator, repositories -> List.of());
    }

    PersistenceValidation(ValidationMode mode, Function<Collection<Class<?>>, List<ValidationViolation>> validator,
                          Function<Collection<Class<?>>, List<ValidationViolation>> repositoryValidator) {
        this.mode = mode;
        this.validator = validator;
        this.repositoryValidator = repositoryValidator;
    }

    /**
     * Creates the validation for the mode configured in the settings; {@code ERROR} when it is not configured.
     *
     * @param settings the settings that may define {@link MappingConfigurations#VALIDATION_MODE}
     * @return the validation
     * @throws MappingException when the configured mode is not {@code ERROR}, {@code WARN} or {@code OFF}
     */
    public static PersistenceValidation of(Settings settings) {
        Objects.requireNonNull(settings, "settings is required");
        String value = settings.get(MappingConfigurations.VALIDATION_MODE, String.class).orElse(null);
        try {
            ValidationMode mode = ValidationMode.resolve(value);
            RuntimeMappingValidator runtime = RuntimeMappingValidator.of(mode);
            return new PersistenceValidation(mode, runtime::validate, runtime::validateRepositories);
        } catch (ValidationConfigurationException exception) {
            throw new MappingException(exception.getMessage(), exception);
        }
    }

    /**
     * Validates the mapped classes and applies the configured policy.
     *
     * @param classes the entity, embeddable and mapped superclass types
     * @throws MappingException in {@code ERROR} mode, listing every violation, when the mapping is invalid
     */
    public void validate(Collection<Class<?>> classes) {
        Objects.requireNonNull(classes, "classes is required");
        if (mode.isEnabled()) {
            report("Invalid persistence mapping", validator.apply(classes));
        }
    }

    /**
     * Validates the repository interfaces and applies the configured policy. The repositories are only discovered when
     * the validation is enabled, so {@code OFF} adds no discovery, reading or parsing.
     *
     * @param repositories supplies the repository interfaces, called at most once
     * @throws MappingException in {@code ERROR} mode, listing every violation, when a repository is invalid
     */
    public void validateRepositories(Supplier<Collection<Class<?>>> repositories) {
        Objects.requireNonNull(repositories, "repositories is required");
        if (mode.isEnabled()) {
            report("Invalid repository declaration", repositoryValidator.apply(repositories.get()));
        }
    }

    private void report(String title, List<ValidationViolation> violations) {
        if (violations.isEmpty()) {
            return;
        }
        if (mode == ValidationMode.WARN) {
            violations.forEach(violation -> LOGGER.warning(violation.message()));
            return;
        }
        throw new MappingException(title + ", found " + violations.size() + " problem(s). Fix them or set "
                + ValidationMode.PROPERTY + " to WARN or OFF:" + violations.stream()
                .map(violation -> System.lineSeparator() + "  " + violation.message())
                .collect(Collectors.joining()));
    }
}
