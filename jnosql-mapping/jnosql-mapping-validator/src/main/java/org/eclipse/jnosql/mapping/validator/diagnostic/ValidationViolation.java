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
package org.eclipse.jnosql.mapping.validator.diagnostic;

import java.util.Comparator;
import java.util.Objects;

/**
 * A structural problem detected by a validation rule. It is independent of severity and of how it is reported,
 * and it is not tied to entities: the subject may be an entity, a repository method or a query expression.
 * Two violations are equal when all their components are equal, which allows deduplication.
 * Internal implementation; not part of the supported API.
 *
 * @param ruleId         the stable rule identifier, such as {@code ID-002}
 * @param subject        the affected validation subject, such as an entity name
 * @param member         the affected member, method, attribute or path, or {@code null} when the whole subject is affected
 * @param description    what is wrong
 * @param recommendation the corrective action
 */
public record ValidationViolation(String ruleId, String subject, String member, String description,
                                  String recommendation) implements Comparable<ValidationViolation> {

    private static final Comparator<ValidationViolation> ORDER = Comparator
            .comparing(ValidationViolation::ruleId)
            .thenComparing(ValidationViolation::subject)
            .thenComparing(ValidationViolation::member, Comparator.nullsFirst(Comparator.naturalOrder()))
            .thenComparing(ValidationViolation::description)
            .thenComparing(ValidationViolation::recommendation);

    /**
     * Creates a violation.
     *
     * @throws NullPointerException     when any component except {@code member} is {@code null}
     * @throws IllegalArgumentException when {@code ruleId}, {@code description} or {@code recommendation} is blank
     */
    public ValidationViolation {
        Objects.requireNonNull(ruleId, "ruleId is required");
        Objects.requireNonNull(subject, "subject is required");
        Objects.requireNonNull(description, "description is required");
        Objects.requireNonNull(recommendation, "recommendation is required");
        if (ruleId.isBlank() || description.isBlank() || recommendation.isBlank()) {
            throw new IllegalArgumentException("ruleId, description and recommendation must not be blank");
        }
    }

    /**
     * Creates a violation that affects the whole subject.
     *
     * @param ruleId         the stable rule identifier
     * @param subject        the affected validation subject
     * @param description    what is wrong
     * @param recommendation the corrective action
     * @return the violation
     * @throws NullPointerException     when any argument is {@code null}
     * @throws IllegalArgumentException when {@code ruleId}, {@code description} or {@code recommendation} is blank
     */
    public static ValidationViolation of(String ruleId, String subject, String description, String recommendation) {
        return new ValidationViolation(ruleId, subject, null, description, recommendation);
    }

    /**
     * Returns the readable message, for example:
     * {@code [JNoSQL ID-002] Customer declares multiple logical identifiers: id and legacyId. Retain a single effective identifier.}
     *
     * @return the message
     */
    public String message() {
        return "[JNoSQL " + ruleId + "] " + description + " " + recommendation;
    }

    @Override
    public int compareTo(ValidationViolation other) {
        return ORDER.compare(this, other);
    }
}
