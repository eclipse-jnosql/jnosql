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

import org.eclipse.jnosql.mapping.validator.model.RepositoryMethod;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Reports pagination, ordering, limit and restriction parameters, and query modifier annotations, on operations that do
 * not run a query. A single {@code Restriction} is the only special parameter a parameter-based deletion accepts.
 */
final class UnsupportedModifiersRule extends OperationSignatureRule {

    static final String LIFECYCLE_ID = "LIF-004";
    static final String DELETION_ID = "DEL-004";

    private static final Set<String> MODIFIERS = Set.of("jakarta.data.repository.OrderBy", "jakarta.data.repository.First",
            "jakarta.data.repository.Select");

    private UnsupportedModifiersRule(String id, Set<OperationAnnotation> operations) {
        super(id, operations);
    }

    static UnsupportedModifiersRule forLifecycle() {
        return new UnsupportedModifiersRule(LIFECYCLE_ID, LIFECYCLE);
    }

    static UnsupportedModifiersRule forDeletion() {
        return new UnsupportedModifiersRule(DELETION_ID, DELETION);
    }

    @Override
    Optional<Finding> inspect(LifecycleSignature signature, RepositoryMethod method, OperationAnnotation operation) {
        boolean restrictionAllowed = operation == OperationAnnotation.DELETE && signature.deletion() != LifecycleSignature.Deletion.LIFECYCLE;
        List<String> offenders = Stream.concat(
                signature.specials().stream().filter(type -> !(restrictionAllowed && isRestriction(type))).map(TypeSignature::displayName),
                MODIFIERS.stream().filter(modifier -> method.annotation(modifier).isPresent()).sorted()
                        .map(modifier -> "@" + modifier.substring(modifier.lastIndexOf('.') + 1))).toList();
        if (offenders.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Finding("declares the unsupported query modifiers " + String.join(", ", offenders),
                "Remove " + String.join(", ", offenders) + "; " + operation.simpleName() + " does not run a query with ordering, limits or pagination."));
    }

    private static boolean isRestriction(TypeSignature type) {
        return LifecycleSignature.RESTRICTION.equals(type.type().name());
    }
}
