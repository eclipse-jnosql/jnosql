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
import org.eclipse.jnosql.mapping.validator.query.QueryCondition;
import org.eclipse.jnosql.mapping.validator.query.QueryTypeChecker;

import java.util.List;
import java.util.Optional;

/**
 * The shared skeleton of the rules that inspect the conditions of automatic queries. A rule examines one query and
 * returns what is wrong with it; the attribute and type semantics are delegated to the shared query components.
 * Internal implementation; not part of the supported API.
 */
abstract class AutomaticQueryRule implements ValidationRule<RepositoryDeclaration> {

    private final String id;

    AutomaticQueryRule(String id) {
        this.id = id;
    }

    abstract List<Finding> inspect(AutomaticQuery query);

    @Override
    public List<ValidationViolation> validate(RepositoryDeclaration repository) {
        return AutomaticQueries.of(repository).stream()
                .flatMap(query -> inspect(query).stream().map(finding -> new ValidationViolation(id, repository.name(),
                        query.method().signature(), "Method " + query.method().signature() + " " + finding.problem() + ".", finding.action())))
                .toList();
    }

    /**
     * Checks a binding against the attribute it names, in the entity of the query.
     */
    static List<Finding> semantic(AutomaticQuery query, ConditionBinding binding) {
        Optional<AttributeResolution> attribute = query.resolve(binding);
        Optional<QueryCondition> condition = attribute.flatMap(resolved -> binding.condition(resolved.name()));
        if (attribute.isEmpty() || condition.isEmpty()) {
            return List.of();
        }
        return QueryTypeChecker.check(attribute.get(), condition.get()).stream()
                .map(problem -> new Finding("parameter '" + binding.parameter().name() + "' is invalid: " + problem.description(),
                        problem.recommendation()))
                .toList();
    }

    /**
     * What a rule found wrong with a query.
     *
     * @param problem the problem, completing the sentence "Method m ..."
     * @param action  the recommended corrective action
     */
    record Finding(String problem, String action) {
    }
}
