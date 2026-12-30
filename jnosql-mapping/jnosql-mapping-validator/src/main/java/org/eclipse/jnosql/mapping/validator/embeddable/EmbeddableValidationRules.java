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

import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.model.EmbeddingContext;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;

import java.util.List;

/**
 * The embeddable rules, selected explicitly. Internal implementation; not part of the supported API.
 */
public final class EmbeddableValidationRules {

    private EmbeddableValidationRules() {
    }

    /**
     * Returns the rules that validate a declaration once: EMB-001, EMB-003 and EMB-004.
     *
     * @return the unmodifiable rules
     */
    public static List<ValidationRule<EntityDeclaration>> declarationRules() {
        return List.of(new ConflictingEmbeddableRolesRule(),
                new EmbeddableIdentifierRule(),
                new EmptyEmbeddableRule());
    }

    /**
     * Returns the rules that validate the effective paths of each owner: EMB-007, EMB-008 and EMB-009.
     *
     * @return the unmodifiable rules
     */
    public static List<ValidationRule<EmbeddingContext>> contextRules() {
        return List.of(new FlatPathCollisionRule(),
                new GroupingPathCollisionRule(),
                new RecursiveEmbeddingRule());
    }
}
