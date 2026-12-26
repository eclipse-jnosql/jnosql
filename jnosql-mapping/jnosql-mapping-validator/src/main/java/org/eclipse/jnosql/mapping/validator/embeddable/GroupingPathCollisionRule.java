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
 * EMB-008: within a group, and between a group name and the other names of its enclosing namespace, distinct
 * effective paths must not resolve to the same name. The same grouping embeddable used by several attributes is
 * valid, because each attribute opens its own group.
 */
final class GroupingPathCollisionRule implements ValidationRule<EmbeddingContext> {

    static final String ID = "EMB-008";

    @Override
    public List<ValidationViolation> validate(EmbeddingContext context) {
        if (!context.owner().isEntity()) {
            return List.of();
        }
        return NamespaceCollision.of(EffectivePaths.of(context.owner(), context.known())).stream()
                .filter(collision -> collision.involvesGroup() || !collision.namespace().isEmpty())
                .map(collision -> violation(context, collision)).toList();
    }

    private static ValidationViolation violation(EmbeddingContext context, NamespaceCollision collision) {
        String where = collision.namespace().isEmpty() ? ""
                : " within the " + String.join(".", collision.namespace()) + " group";
        return new ValidationViolation(ID, context.owner().qualifiedName(), collision.paths().getFirst().property(),
                context.owner().simpleName() + " declares " + collision.count() + " persistent paths resolving to "
                        + collision.name() + where + ": " + collision.describePaths() + ".",
                "Rename one mapped path or group.");
    }
}
