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
package org.eclipse.jnosql.mapping.validator.embeddable;

import org.eclipse.jnosql.mapping.validator.attribute.EffectivePaths;
import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.model.EmbeddingContext;

import java.util.List;

/**
 * EMB-007: in the owner namespace, which flat embeddables share with their owner, distinct effective paths must
 * not resolve to the same storage name. The names are resolved as the mapping does, so a flat attribute keeps its
 * own name and no separator is assumed. Collisions that involve a group name belong to EMB-008.
 */
final class FlatPathCollisionRule implements ValidationRule<EmbeddingContext> {

    static final String ID = "EMB-007";

    @Override
    public List<ValidationViolation> validate(EmbeddingContext context) {
        if (!context.owner().isEntity()) {
            return List.of();
        }
        return NamespaceCollision.of(EffectivePaths.of(context.owner(), context.known())).stream()
                .filter(collision -> collision.namespace().isEmpty() && !collision.involvesGroup())
                .map(collision -> violation(context, collision)).toList();
    }

    private static ValidationViolation violation(EmbeddingContext context, NamespaceCollision collision) {
        return new ValidationViolation(ID, context.owner().qualifiedName(), collision.paths().getFirst().property(),
                context.owner().simpleName() + " declares " + collision.count() + " persistent paths resolving to "
                        + collision.name() + ": " + collision.describePaths() + ".",
                "Rename one mapped attribute or choose a supported non-conflicting embedding strategy.");
    }
}
