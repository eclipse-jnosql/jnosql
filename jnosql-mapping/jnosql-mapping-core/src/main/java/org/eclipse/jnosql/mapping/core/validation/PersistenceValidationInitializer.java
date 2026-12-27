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
import org.eclipse.jnosql.mapping.metadata.GroupEntityMetadata;

/**
 * Validates the discovered entity metadata once, when the application scope starts, whichever
 * {@link GroupEntityMetadata} implementation discovered the classes. It does not depend on annotation processing.
 */
@ApplicationScoped
class PersistenceValidationInitializer {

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
        if (groups.isResolvable()) {
            PersistenceValidation.of(MicroProfileSettings.INSTANCE).validate(groups.get().classes().keySet());
        }
    }
}
