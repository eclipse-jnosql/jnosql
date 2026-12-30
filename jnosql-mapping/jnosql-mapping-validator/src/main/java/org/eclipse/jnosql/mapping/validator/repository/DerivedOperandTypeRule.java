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

import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;
import org.eclipse.jnosql.mapping.validator.query.AttributeResolution;
import org.eclipse.jnosql.mapping.validator.query.QueryCompatibility;
import org.eclipse.jnosql.mapping.validator.query.QueryCondition;
import org.eclipse.jnosql.mapping.validator.query.QueryOperand;
import org.eclipse.jnosql.mapping.validator.query.QueryOperation;
import org.eclipse.jnosql.mapping.validator.query.QueryTypeChecker;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code MTH-005}: a parameter whose type does not suit the attribute, or an operator that does not suit the attribute
 * type, including {@code IgnoreCase} on a non-textual attribute. The parameters are matched to the comparisons in
 * order, and the semantics are the shared query semantics. Nothing is reported when the parameter count is wrong, which
 * {@code MTH-004} reports, or when the attribute is unknown or unresolved.
 */
final class DerivedOperandTypeRule extends DerivedQueryRule {

    static final String ID = "MTH-005";

    private static final TypeSignature BOOLEAN = TypeSignature.of(TypeDescriptor.of("java.lang.Boolean"));

    DerivedOperandTypeRule() {
        super(ID);
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(DerivedQuery query) {
        if (query.parsed().parameters() != query.ordinary().size()) {
            return List.of();
        }
        List<AutomaticQueryRule.Finding> findings = new ArrayList<>();
        int next = 0;
        for (DerivedCondition condition : query.parsed().conditions()) {
            List<TypeSignature> types = query.ordinary().subList(next, next + condition.parameters());
            next += condition.parameters();
            findings.addAll(inspect(query, condition, types));
        }
        return findings;
    }

    private static List<AutomaticQueryRule.Finding> inspect(DerivedQuery query, DerivedCondition condition, List<TypeSignature> types) {
        AttributeResolution attribute = query.attributes().resolve(condition.attribute());
        if (!attribute.found() || condition.operation().isEmpty()) {
            return List.of();
        }
        List<AutomaticQueryRule.Finding> findings = new ArrayList<>();
        if (condition.ignoreCase() && !attribute.converted() && attribute.type() != null
                && QueryOperation.TEXT.supports(attribute.type()) == QueryCompatibility.INCOMPATIBLE) {
            findings.add(new AutomaticQueryRule.Finding("applies IgnoreCase to the attribute '" + condition.attribute()
                    + "' of type " + attribute.type().simpleName(), "Remove IgnoreCase, which applies only to text attributes."));
        }
        List<QueryOperand> operands = types.isEmpty() && !condition.isNullCheck() ? List.of(QueryOperand.value(BOOLEAN))
                : types.stream().map(QueryOperand::value).toList();
        QueryCondition semantic = new QueryCondition(attribute.name(), condition.operation().get(), operands);
        QueryTypeChecker.check(attribute, semantic).forEach(problem -> findings.add(new AutomaticQueryRule.Finding(
                "has an invalid condition on '" + condition.attribute() + "': " + problem.description(), problem.recommendation())));
        return findings;
    }
}
