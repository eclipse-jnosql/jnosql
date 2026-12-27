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
package org.eclipse.jnosql.mapping.validator.repository;

import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.model.RepositoryDeclaration;

import java.util.List;

final class UnsupportedRepositoryDeclarationRule implements ValidationRule<RepositoryDeclaration> {

    static final String ID = "REP-001";

    @Override
    public List<ValidationViolation> validate(RepositoryDeclaration repository) {
        if (repository.interfaceType()) {
            return List.of();
        }
        return List.of(ValidationViolation.of(ID, repository.name(),
                "Repository " + repository.simpleName() + " is not an interface, so it cannot be implemented as a repository.",
                "Declare " + repository.simpleName() + " as an interface."));
    }
}
