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

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.Initialized;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import org.eclipse.jnosql.mapping.core.config.MicroProfileSettings;
import org.eclipse.jnosql.mapping.metadata.ClassScanner;
import org.eclipse.jnosql.mapping.metadata.GroupEntityMetadata;
import org.eclipse.jnosql.mapping.metadata.MetadataException;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Validates the discovered entity metadata and the repositories once, when the application scope starts, whichever
 * {@link GroupEntityMetadata} and {@link ClassScanner} implementation discovered them. It does not depend on
 * annotation processing, and with {@code OFF} it discovers and reads nothing.
 */
@ApplicationScoped
class PersistenceValidationInitializer {

    private static final Logger LOGGER = Logger.getLogger(PersistenceValidationInitializer.class.getName());

    private final Instance<GroupEntityMetadata> groups;

    @Inject
    PersistenceValidationInitializer(Instance<GroupEntityMetadata> groups) {
        this.groups = groups;
    }

    /**
     * Required by CDI for the client proxy.
     */
    PersistenceValidationInitializer() {
        this.groups = null;
    }

    void validate(@Observes @Initialized(ApplicationScoped.class) Object startup) {
        PersistenceValidation validation = PersistenceValidation.of(MicroProfileSettings.INSTANCE);
        if (groups.isResolvable()) {
            validation.validate(groups.get().classes().keySet());
        }
        validation.validateRepositories(PersistenceValidationInitializer::repositories);
    }

    private static Collection<Class<?>> repositories() {
        try {
            ClassScanner scanner = ClassScanner.load();
            Set<Class<?>> repositories = new LinkedHashSet<>(scanner.repositories());
            repositories.addAll(scanner.customRepositories());
            return repositories;
        } catch (MetadataException | LinkageError exception) {
            LOGGER.log(Level.FINE, "No ClassScanner available, repositories are not validated at startup", exception);
            return Set.of();
        }
    }
}
