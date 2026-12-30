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
import org.eclipse.jnosql.mapping.validator.identifier.LogicalIdentifier;
import org.eclipse.jnosql.mapping.validator.identifier.LogicalIdentifiers;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.eclipse.jnosql.mapping.validator.model.RepositoryDeclaration;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import java.util.List;
import java.util.Optional;

/**
 * Compares the key of a built-in repository interface with the effective identifier of its entity. Primitives and
 * wrappers are equivalent because the types are compared erased and boxed; a supertype such as {@code Object} is not.
 * Entities without exactly one identifier are left to the mapping validation.
 */
final class BuiltInIdentifierRule implements ValidationRule<RepositoryDeclaration> {

    static final String ID = "BIR-002";

    @Override
    public List<ValidationViolation> validate(RepositoryDeclaration repository) {
        return GenericHierarchy.of(repository).builtIns().stream()
                .filter(builtIn -> builtIn.arguments().size() >= 2)
                .map(builtIn -> check(repository, builtIn))
                .flatMap(Optional::stream)
                .toList();
    }

    private static Optional<ValidationViolation> check(RepositoryDeclaration repository, TypeSignature builtIn) {
        TypeSignature entity = builtIn.arguments().get(0);
        TypeSignature key = builtIn.arguments().get(1);
        EntityDeclaration declaration = repository.entities().get(entity.type().name());
        if (declaration == null || !key.isResolved() || key.isArray()) {
            return Optional.empty();
        }
        return LogicalIdentifiers.of(declaration).effective()
                .filter(identifier -> identifier.type().isResolved() && !identifier.type().name().equals(key.type().name()))
                .map(identifier -> violation(repository, builtIn, entity, key, identifier));
    }

    private static ValidationViolation violation(RepositoryDeclaration repository, TypeSignature builtIn, TypeSignature entity,
                                                 TypeSignature key, LogicalIdentifier identifier) {
        return ValidationViolation.of(ID, repository.name(),
                "Repository " + repository.simpleName() + " declares " + key.displayName() + " as the key of " + entity.displayName()
                        + ", but the effective identifier " + identifier.property() + " is " + identifier.type().simpleName() + ".",
                "Use " + identifier.type().simpleName() + " as the second type argument of " + builtIn.type().simpleName() + ".");
    }
}
