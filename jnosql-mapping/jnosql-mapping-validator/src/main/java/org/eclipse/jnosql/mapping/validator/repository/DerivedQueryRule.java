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
import org.eclipse.jnosql.mapping.validator.model.RepositoryDeclaration;
import org.eclipse.jnosql.mapping.validator.query.AttributeResolution;

import java.util.List;
import java.util.Optional;


/**
 * The shared skeleton of the rules that inspect derived query methods. A rule examines one query and returns what is
 * wrong with it. Rules other than the syntax rule never see a method name the parser rejected, so one syntax error is
 * not followed by derivative diagnostics. Internal implementation; not part of the supported API.
 */
abstract class DerivedQueryRule implements ValidationRule<RepositoryDeclaration> {

    private final String id;

    DerivedQueryRule(String id) {
        this.id = id;
    }

    abstract List<AutomaticQueryRule.Finding> inspect(DerivedQuery query);

    boolean accepts(DerivedQuery query) {
        return query.parsed().valid();
    }

    @Override
    public List<ValidationViolation> validate(RepositoryDeclaration repository) {
        return DerivedQueries.of(repository).stream().filter(this::accepts)
                .flatMap(query -> inspect(query).stream().map(finding -> new ValidationViolation(id, repository.name(),
                        query.method().signature(), "Method " + query.method().signature() + " " + finding.problem() + ".", finding.action())))
                .toList();
    }

    /**
     * Returns whether the entity definitely lacks the attribute.
     */
    static boolean unknown(DerivedQuery query, String attribute) {
        Optional<AttributeResolution> resolution = Optional.of(query.attributes().resolve(attribute));
        return resolution.filter(found -> found.status() == AttributeResolution.Status.UNKNOWN).isPresent();
    }
}
