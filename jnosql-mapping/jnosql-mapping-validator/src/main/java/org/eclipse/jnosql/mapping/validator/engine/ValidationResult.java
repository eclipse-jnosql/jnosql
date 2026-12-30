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

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;

/**
 * The immutable outcome of a validation: deduplicated violations in a deterministic order.
 * It carries no severity; the reporting policy belongs to the integration.
 * Internal implementation; not part of the supported API.
 */
public final class ValidationResult {

    private static final ValidationResult VALID = new ValidationResult(List.of());

    private final List<ValidationViolation> violations;

    private ValidationResult(List<ValidationViolation> violations) {
        this.violations = violations;
    }

    /**
     * Returns the result without violations.
     *
     * @return the valid result
     */
    public static ValidationResult valid() {
        return VALID;
    }

    /**
     * Creates a result, removing duplicate violations and sorting the remaining ones.
     *
     * @param violations the violations found
     * @return the result, which is {@link #valid()} when there are no violations
     * @throws NullPointerException when the collection or any of its elements is {@code null}
     */
    public static ValidationResult of(Collection<ValidationViolation> violations) {
        Objects.requireNonNull(violations, "violations is required");
        if (violations.isEmpty()) {
            return VALID;
        }
        return new ValidationResult(List.copyOf(new TreeSet<>(violations)));
    }

    /**
     * Returns the violations.
     *
     * @return the unmodifiable, sorted and deduplicated violations
     */
    public List<ValidationViolation> violations() {
        return violations;
    }

    /**
     * Indicates whether no violation was found.
     *
     * @return {@code true} when there are no violations
     */
    public boolean isValid() {
        return violations.isEmpty();
    }

    /**
     * Returns the readable message of each violation.
     *
     * @return the unmodifiable messages, in the order of {@link #violations()}
     */
    public List<String> messages() {
        return violations.stream().map(ValidationViolation::message).toList();
    }

    @Override
    public boolean equals(Object o) {
        return this == o || o instanceof ValidationResult that && violations.equals(that.violations);
    }

    @Override
    public int hashCode() {
        return violations.hashCode();
    }

    @Override
    public String toString() {
        return "ValidationResult{violations=" + violations + '}';
    }
}
