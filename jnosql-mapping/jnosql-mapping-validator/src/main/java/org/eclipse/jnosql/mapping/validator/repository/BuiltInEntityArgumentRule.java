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
import org.eclipse.jnosql.mapping.validator.model.AnnotationDeclaration;
import org.eclipse.jnosql.mapping.validator.model.RepositoryDeclaration;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import java.util.List;

final class BuiltInEntityArgumentRule implements ValidationRule<RepositoryDeclaration> {

    static final String ID = "BIR-001";

    @Override
    public List<ValidationViolation> validate(RepositoryDeclaration repository) {
        return GenericHierarchy.of(repository).builtIns().stream()
                .map(builtIn -> check(repository, builtIn))
                .flatMap(List::stream)
                .toList();
    }

    private static List<ValidationViolation> check(RepositoryDeclaration repository, TypeSignature builtIn) {
        String name = builtIn.type().simpleName();
        if (builtIn.arguments().size() < 2) {
            return List.of(ValidationViolation.of(ID, repository.name(),
                    "Repository " + repository.simpleName() + " extends " + name + " without the entity and key type arguments.",
                    "Declare " + name + "<Entity, Key> with a Jakarta NoSQL entity and its identifier type."));
        }
        TypeSignature entity = builtIn.arguments().get(0);
        if (!entity.isResolved() || isEntity(repository, entity) || !isKnown(repository, entity)) {
            return List.of();
        }
        return List.of(ValidationViolation.of(ID, repository.name(),
                "Repository " + repository.simpleName() + " extends " + name + " with " + entity.displayName()
                        + ", which is not a Jakarta NoSQL entity.",
                "Use a type annotated with @Entity as the first type argument of " + name + "."));
    }

    private static boolean isKnown(RepositoryDeclaration repository, TypeSignature entity) {
        return entity.primitive() || entity.isArray() || repository.typeAnnotations().containsKey(entity.type().name());
    }

    private static boolean isEntity(RepositoryDeclaration repository, TypeSignature entity) {
        return !entity.primitive() && !entity.isArray() && AnnotationDeclaration
                .find(repository.typeAnnotations().getOrDefault(entity.type().name(), List.of()), RepositoryOwnershipResolver.ENTITY).isPresent();
    }
}
