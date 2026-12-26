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
package org.eclipse.jnosql.mapping.validator.engine;

import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;

import java.util.List;

/**
 * A focused, deterministic validation check over a validation context. A rule only reports what is wrong:
 * it must not log, depend on the validation mode, or throw integration-specific exceptions.
 * Internal implementation; not part of the supported API.
 *
 * @param <C> the validation context the rule consumes
 */
@FunctionalInterface
public interface ValidationRule<C> {

    /**
     * Checks the context.
     *
     * @param context the validation context
     * @return the violations found, or an empty list when the context is valid; never {@code null}
     */
    List<ValidationViolation> validate(C context);
}
