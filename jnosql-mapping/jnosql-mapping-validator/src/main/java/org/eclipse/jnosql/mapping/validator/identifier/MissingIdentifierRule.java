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
package org.eclipse.jnosql.mapping.validator.identifier;

import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;

import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * ID-001: an entity whose persistence contract requires an identity must have an effective identifier.
 * The declaration does not say which contract applies (key-value requires an identifier, time series does
 * not), so the requirement is supplied by the caller that knows it instead of being assumed here.
 * Mapped superclasses, embeddables, abstract types and unsupported kinds are not required to declare one.
 */
public final class MissingIdentifierRule implements ValidationRule<EntityDeclaration> {

    static final String ID = "ID-001";

    private final Predicate<EntityDeclaration> requiresIdentifier;

    /**
     * Creates the rule.
     *
     * @param requiresIdentifier tells whether the persistence contract of the entity requires an identifier
     * @throws NullPointerException when the predicate is {@code null}
     */
    public MissingIdentifierRule(Predicate<EntityDeclaration> requiresIdentifier) {
        this.requiresIdentifier = Objects.requireNonNull(requiresIdentifier, "requiresIdentifier is required");
    }

    @Override
    public List<ValidationViolation> validate(EntityDeclaration declaration) {
        if (!declaration.isEntity() || declaration.abstractType() || declaration.unsupportedKind()
                || !requiresIdentifier.test(declaration) || !LogicalIdentifiers.of(declaration).isEmpty()) {
            return List.of();
        }
        return List.of(ValidationViolation.of(ID, declaration.qualifiedName(),
                "Entity " + declaration.simpleName() + " has no effective identifier.",
                "Declare or inherit a supported identifier mapping."));
    }
}
