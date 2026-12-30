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

import org.eclipse.jnosql.communication.Condition;
import org.eclipse.jnosql.communication.query.ConditionQueryValue;
import org.eclipse.jnosql.communication.query.DeleteQuery;
import org.eclipse.jnosql.communication.query.QueryCondition;
import org.eclipse.jnosql.communication.query.SelectQuery;
import org.eclipse.jnosql.communication.query.Where;
import org.eclipse.jnosql.communication.query.method.DeleteMethodProvider;
import org.eclipse.jnosql.communication.query.method.SelectMethodProvider;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Integrates the existing method name parsers of the communication layer, the same providers, and therefore the same
 * grammar and cache, the runtime uses. The parser result is read into {@link DerivedMethod}; no syntax is interpreted
 * here. The entity name only keys the parser cache, because the name of a derived query does not depend on it.
 * Internal implementation; not part of the supported API.
 */
final class DerivedMethodParser {

    private static final String FIND_ALL = "findAll";
    private static final String ENTITY = "entity";

    private DerivedMethodParser() {
    }

    static DerivedMethod parse(String methodName, DerivedAction action) {
        if (FIND_ALL.equals(methodName)) {
            return new DerivedMethod(action, List.of(), List.of(), 0, "");
        }
        try {
            return read(methodName, action);
        } catch (RuntimeException exception) {
            return DerivedMethod.invalid(action, String.valueOf(exception.getMessage()));
        }
    }

    private static DerivedMethod read(String methodName, DerivedAction action) {
        if (action == DerivedAction.DELETE) {
            DeleteQuery delete = DeleteMethodProvider.INSTANCE.apply(methodName, ENTITY);
            return new DerivedMethod(action, conditions(delete.where()), List.of(), 0, "");
        }
        SelectQuery select = SelectMethodProvider.INSTANCE.apply(methodName, ENTITY);
        List<String> ordering = select.orderBy().stream().map(sort -> sort.property()).toList();
        return new DerivedMethod(action, conditions(select.where()), ordering, select.limit(), "");
    }

    private static List<DerivedCondition> conditions(Optional<Where> where) {
        List<DerivedCondition> conditions = new ArrayList<>();
        where.ifPresent(found -> collect(found.condition(), false, conditions));
        return List.copyOf(conditions);
    }

    private static void collect(QueryCondition condition, boolean ignoreCase, List<DerivedCondition> conditions) {
        if (condition.value() instanceof ConditionQueryValue nested) {
            boolean ignored = ignoreCase || condition.condition() == Condition.IGNORE_CASE;
            nested.get().forEach(child -> collect(child, ignored, conditions));
            return;
        }
        conditions.add(new DerivedCondition(condition.name(), condition.condition(), ignoreCase, condition.value()));
    }
}
