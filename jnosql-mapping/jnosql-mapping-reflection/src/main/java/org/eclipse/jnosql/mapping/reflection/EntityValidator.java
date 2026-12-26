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
import org.eclipse.jnosql.mapping.validator.config.ValidationMode;
import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationEngine;
import org.eclipse.jnosql.mapping.validator.engine.ValidationResult;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * Applies the shared validation engine to {@link EntityMetadata} and reports the outcome according to the
 * {@link ValidationMode}: ERROR rejects the metadata with a {@link MetadataException}, WARN logs each violation,
 * and OFF does no work. It only consumes the metadata contract, so it is independent of how the metadata was produced.
 */
final class EntityValidator {

    private static final Logger LOGGER = Logger.getLogger(EntityValidator.class.getName());

    private final ValidationEngine<EntityMetadata> engine;

    EntityValidator(ValidationEngine<EntityMetadata> engine) {
        this.engine = Objects.requireNonNull(engine, "engine is required");
    }

    /**
     * Creates a validator for the configured mode and the entity rules currently in force.
     *
     * @return the validator
     */
    static EntityValidator fromConfiguration() {
        return new EntityValidator(ValidationEngine.of(ValidationModeResolver.resolve(), rules()));
    }

    // New entity rule categories are added here, so providers never select or run rules.
    private static List<ValidationRule<EntityMetadata>> rules() {
        return List.of();
    }

    boolean isEnabled() {
        return engine.isEnabled();
    }

    /**
     * Validates the metadata and reports the violations of all of them at once.
     *
     * @param entities the metadata to validate, evaluated lazily so that OFF does not traverse it
     * @throws MetadataException when the mode is ERROR and a violation is found
     */
    void validate(Supplier<? extends Collection<EntityMetadata>> entities) {
        if (!engine.isEnabled()) {
            return;
        }
        List<ValidationViolation> violations = new ArrayList<>();
        for (EntityMetadata entity : entities.get()) {
            violations.addAll(engine.validate(entity).violations());
        }
        report(ValidationResult.of(violations));
    }

    /**
     * Validates one metadata.
     *
     * @param entity the metadata to validate
     * @throws MetadataException when the mode is ERROR and a violation is found
     */
    void validate(EntityMetadata entity) {
        if (!engine.isEnabled()) {
            return;
        }
        report(engine.validate(entity));
    }

    private void report(ValidationResult result) {
        if (result.isValid()) {
            return;
        }
        if (engine.mode() == ValidationMode.ERROR) {
            throw new MetadataException("Invalid persistence mapping: " + String.join(" ", result.messages()));
        }
        result.messages().forEach(LOGGER::warning);
    }
}
