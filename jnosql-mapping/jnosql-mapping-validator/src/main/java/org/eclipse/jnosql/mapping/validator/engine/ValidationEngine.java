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

import org.eclipse.jnosql.mapping.validator.config.ValidationMode;
import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Runs an explicitly selected set of independent rules over a context and aggregates their violations.
 * The engine is created once per lifecycle with the resolved mode and is immutable and thread-safe as long as
 * its rules are. It neither logs nor throws because of violations; reporting belongs to the integration.
 * Internal implementation; not part of the supported API.
 *
 * @param <C> the validation context
 */
public final class ValidationEngine<C> {

    private final ValidationMode mode;
    private final List<ValidationRule<C>> rules;

    private ValidationEngine(ValidationMode mode, List<ValidationRule<C>> rules) {
        this.mode = mode;
        this.rules = rules;
    }

    /**
     * Creates an engine.
     *
     * @param mode  the resolved validation mode
     * @param rules the rules to execute, in any order; the result order does not depend on it
     * @param <C>   the validation context
     * @return the engine
     * @throws NullPointerException when an argument or a rule is {@code null}
     */
    public static <C> ValidationEngine<C> of(ValidationMode mode, List<? extends ValidationRule<C>> rules) {
        Objects.requireNonNull(mode, "mode is required");
        Objects.requireNonNull(rules, "rules is required");
        return new ValidationEngine<>(mode, List.copyOf(rules));
    }

    /**
     * Returns the validation mode.
     *
     * @return the mode
     */
    public ValidationMode mode() {
        return mode;
    }

    /**
     * Indicates whether validating does any work. Callers should check it before building a validation
     * context so that {@link ValidationMode#OFF} avoids any additional metadata traversal.
     *
     * @return {@code false} when the mode is {@link ValidationMode#OFF}
     */
    public boolean isEnabled() {
        return mode.isEnabled();
    }

    /**
     * Executes every rule and aggregates the violations.
     * With {@link ValidationMode#OFF} no rule is executed and the context is not inspected.
     *
     * @param context the validation context
     * @return the deduplicated and sorted violations
     * @throws NullPointerException when the validation is enabled and the context is {@code null}
     */
    public ValidationResult validate(C context) {
        if (!isEnabled()) {
            return ValidationResult.valid();
        }
        Objects.requireNonNull(context, "context is required");
        List<ValidationViolation> violations = new ArrayList<>();
        for (ValidationRule<C> rule : rules) {
            violations.addAll(rule.validate(context));
        }
        return ValidationResult.of(violations);
    }

    @Override
    public String toString() {
        return "ValidationEngine{mode=" + mode + ", rules=" + rules.size() + '}';
    }
}
