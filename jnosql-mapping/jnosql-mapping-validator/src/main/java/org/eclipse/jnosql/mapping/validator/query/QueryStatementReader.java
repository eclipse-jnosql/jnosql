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
package org.eclipse.jnosql.mapping.validator.query;

import org.eclipse.jnosql.communication.Condition;
import org.eclipse.jnosql.communication.query.ArrayQueryValue;
import org.eclipse.jnosql.communication.query.ConditionQueryValue;
import org.eclipse.jnosql.communication.query.DeleteQuery;
import org.eclipse.jnosql.communication.query.Function;
import org.eclipse.jnosql.communication.query.NullQueryValue;
import org.eclipse.jnosql.communication.query.QueryCondition;
import org.eclipse.jnosql.communication.query.QueryPath;
import org.eclipse.jnosql.communication.query.QueryValue;
import org.eclipse.jnosql.communication.query.SelectQuery;
import org.eclipse.jnosql.communication.query.UpdateItem;
import org.eclipse.jnosql.communication.query.UpdateQuery;
import org.eclipse.jnosql.communication.query.ValueType;
import org.eclipse.jnosql.communication.query.Where;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Reduces the queries the Jakarta Query parser produced to a {@link QueryStatement}. A bare name on the right of a
 * comparison may be an enum constant, because the grammar cannot tell it from an attribute, so it is never reported as
 * an attribute and is only typed when it does resolve to one.
 */
final class QueryStatementReader {

    private static final String IDENTIFIER_FUNCTION = "id(this)";
    private static final String IDENTIFIER = "id";

    private final Set<String> attributes = new LinkedHashSet<>();
    private final Set<QueryPlaceholder> placeholders = new LinkedHashSet<>();
    private final List<QueryComparison> comparisons = new ArrayList<>();

    QueryStatement select(SelectQuery query) {
        List<String> selections = query.fields().stream().map(QueryStatementReader::normalize).toList();
        attributes.addAll(selections);
        query.where().ifPresent(this::where);
        query.orderBy().forEach(sort -> attributes.add(normalize(sort.property())));
        String entity = QueryStatementParser.ABSENT_ENTITY.equals(query.entity()) ? null : query.entity();
        return statement(QueryStatement.Kind.SELECT, entity, selections, query.isCount());
    }

    QueryStatement update(UpdateQuery query) {
        query.set().forEach(this::assignment);
        query.where().ifPresent(this::where);
        return statement(QueryStatement.Kind.UPDATE, query.entity(), List.of(), false);
    }

    QueryStatement delete(DeleteQuery query) {
        query.where().ifPresent(this::where);
        return statement(QueryStatement.Kind.DELETE, query.entity(), List.of(), false);
    }

    private QueryStatement statement(QueryStatement.Kind kind, String entity, List<String> selections, boolean aggregate) {
        return new QueryStatement(kind, entity == null ? "" : entity, selections, aggregate, List.copyOf(attributes), comparisons,
                List.copyOf(placeholders), "");
    }

    private void assignment(UpdateItem item) {
        String name = normalize(item.name());
        attributes.add(name);
        QueryValue<?> value = item.value();
        reference(value, false);
        if (value != NullQueryValue.INSTANCE) {
            comparisons.add(new QueryComparison(name, QueryOperation.EQUALITY, List.of(term(value))));
        }
    }

    private void where(Where where) {
        condition(where.condition());
    }

    private void condition(QueryCondition condition) {
        Condition kind = condition.condition();
        if (kind == Condition.AND || kind == Condition.OR || kind == Condition.NOT) {
            ((ConditionQueryValue) condition.rightOperand()).get().forEach(this::condition);
        } else {
            comparison(condition);
        }
    }

    private void comparison(QueryCondition condition) {
        QueryValue<?> left = condition.leftOperand();
        QueryValue<?> right = condition.rightOperand();
        reference(left, true);
        reference(right, false);
        if (left instanceof QueryPath path) {
            comparisons.addAll(comparisonsOn(normalize(path.get()), condition, right));
        } else if (right instanceof QueryPath path && symmetric(condition)) {
            comparisons.add(new QueryComparison(normalize(path.get()), operation(condition, left), List.of(term(left))));
        }
    }

    private static List<QueryComparison> comparisonsOn(String attribute, QueryCondition condition, QueryValue<?> right) {
        return switch (condition.condition()) {
            case BETWEEN -> between(attribute, items(right));
            case IN -> in(attribute, items(right));
            case EQUALS, GREATER_THAN, GREATER_EQUALS_THAN, LESSER_THAN, LESSER_EQUALS_THAN, LIKE ->
                    List.of(new QueryComparison(attribute, operation(condition, right), right == NullQueryValue.INSTANCE ? List.of() : List.of(term(right))));
            default -> List.of();
        };
    }

    private static List<QueryComparison> between(String attribute, List<QueryValue<?>> bounds) {
        return bounds.size() == 2 ? List.of(new QueryComparison(attribute, QueryOperation.RANGE, bounds.stream().map(QueryStatementReader::term).toList()))
                : List.of();
    }

    private static List<QueryComparison> in(String attribute, List<QueryValue<?>> items) {
        if (items.size() == 1) {
            return List.of(new QueryComparison(attribute, QueryOperation.MEMBERSHIP, List.of(term(items.get(0)))));
        }
        return items.stream().map(item -> new QueryComparison(attribute, QueryOperation.EQUALITY, List.of(term(item)))).toList();
    }

    private static boolean symmetric(QueryCondition condition) {
        return switch (condition.condition()) {
            case EQUALS, GREATER_THAN, GREATER_EQUALS_THAN, LESSER_THAN, LESSER_EQUALS_THAN -> true;
            default -> false;
        };
    }

    private static QueryOperation operation(QueryCondition condition, QueryValue<?> operand) {
        return switch (condition.condition()) {
            case EQUALS -> operand == NullQueryValue.INSTANCE ? QueryOperation.NULL_CHECK : QueryOperation.EQUALITY;
            case LIKE -> QueryOperation.TEXT;
            default -> QueryOperation.ORDERED;
        };
    }

    private void reference(QueryValue<?> value, boolean definite) {
        switch (value.type()) {
            case PATH -> {
                if (definite) {
                    attributes.add(normalize(((QueryPath) value).get()));
                }
            }
            case PARAMETER -> placeholder(String.valueOf(value.get())).ifPresent(placeholders::add);
            case ARRAY -> items(value).forEach(item -> reference(item, false));
            case FUNCTION -> {
                for (Object argument : ((Function) value.get()).params()) {
                    argument(argument);
                }
            }
            default -> {
            }
        }
    }

    private void argument(Object argument) {
        if (argument instanceof QueryValue<?> value) {
            reference(value, true);
        }
    }

    // The parser strips the colon of a named parameter and keeps the question mark of a positional one.
    private static Optional<QueryPlaceholder> placeholder(String text) {
        return text.startsWith("?") ? QueryPlaceholder.parse(text) : Optional.of(QueryPlaceholder.named(text));
    }

    private static List<QueryValue<?>> items(QueryValue<?> value) {
        return value.type() == ValueType.ARRAY ? List.of(((ArrayQueryValue) value).get()) : List.of();
    }

    private static QueryTerm term(QueryValue<?> value) {
        return switch (value.type()) {
            case PATH -> new QueryTerm.AttributeTerm(normalize(((QueryPath) value).get()));
            case PARAMETER -> placeholder(String.valueOf(value.get())).<QueryTerm>map(QueryTerm.ParameterTerm::new)
                    .orElseGet(QueryTerm.OpaqueTerm::new);
            default -> new QueryTerm.OpaqueTerm();
        };
    }

    private static String normalize(String path) {
        return IDENTIFIER_FUNCTION.equals(path) ? IDENTIFIER : path;
    }
}
