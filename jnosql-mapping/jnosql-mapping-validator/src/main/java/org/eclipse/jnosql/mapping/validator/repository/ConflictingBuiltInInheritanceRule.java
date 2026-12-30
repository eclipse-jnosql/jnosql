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
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Reports built-in repository interfaces inherited with different entity or key types, which the repository cannot
 * satisfy at the same time. Unresolved type arguments never conflict.
 */
final class ConflictingBuiltInInheritanceRule implements ValidationRule<RepositoryDeclaration> {

    static final String ID = "BIR-003";

    @Override
    public List<ValidationViolation> validate(RepositoryDeclaration repository) {
        List<TypeSignature> builtIns = GenericHierarchy.of(repository).builtIns().stream()
                .filter(builtIn -> builtIn.arguments().size() >= 2).toList();
        return List.of(describe(repository, "entity types", names(builtIns, 0)), describe(repository, "key types", names(builtIns, 1))).stream()
                .flatMap(Optional::stream)
                .toList();
    }

    private static Set<String> names(List<TypeSignature> builtIns, int index) {
        return builtIns.stream().map(builtIn -> builtIn.arguments().get(index)).filter(TypeSignature::isResolved)
                .map(TypeSignature::displayName).collect(Collectors.toCollection(TreeSet::new));
    }

    private static Optional<ValidationViolation> describe(RepositoryDeclaration repository, String role, Set<String> names) {
        if (names.size() < 2) {
            return Optional.empty();
        }
        return Optional.of(ValidationViolation.of(ID, repository.name(),
                "Repository " + repository.simpleName() + " inherits built-in repository interfaces with conflicting " + role + ": "
                        + String.join(" and ", names) + ".",
                "Extend the built-in repository interfaces with a single entity and key type."));
    }
}
