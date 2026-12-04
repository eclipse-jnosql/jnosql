/*
 *  Copyright (c) 2025 Contributors to the Eclipse Foundation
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
package org.eclipse.jnosql.mapping.semistructured.query;

import jakarta.data.constraint.AtLeast;
import jakarta.data.constraint.AtMost;
import jakarta.data.constraint.Between;
import jakarta.data.constraint.Constraint;
import jakarta.data.constraint.EqualTo;
import jakarta.data.constraint.GreaterThan;
import jakarta.data.constraint.In;
import jakarta.data.constraint.LessThan;
import jakarta.data.constraint.Like;
import jakarta.data.constraint.NotBetween;
import jakarta.data.constraint.NotEqualTo;
import jakarta.data.constraint.NotIn;
import jakarta.data.constraint.NotLike;
import jakarta.data.constraint.NotNull;
import jakarta.data.constraint.Null;
import jakarta.data.expression.Expression;
import jakarta.data.restrict.BasicRestriction;
import jakarta.data.restrict.CompositeRestriction;
import jakarta.data.restrict.Restriction;
import org.eclipse.jnosql.communication.Condition;
import org.eclipse.jnosql.communication.Params;
import org.eclipse.jnosql.communication.ReferenceToken;
import org.eclipse.jnosql.communication.Value;
import org.eclipse.jnosql.communication.function.ScalarOperation;
import org.eclipse.jnosql.communication.semistructured.CriteriaCondition;
import org.eclipse.jnosql.communication.semistructured.CriteriaOperand;
import org.eclipse.jnosql.communication.semistructured.Values;
import org.eclipse.jnosql.mapping.core.Converters;
import org.eclipse.jnosql.mapping.metadata.EntityMetadata;
import org.eclipse.jnosql.mapping.semistructured.query.RestrictionExpressionConverter.Converted;
import org.eclipse.jnosql.mapping.semistructured.query.RestrictionExpressionConverter.Evaluable;
import org.eclipse.jnosql.mapping.semistructured.query.RestrictionExpressionConverter.LiteralValue;
import org.eclipse.jnosql.mapping.semistructured.query.RestrictionExpressionConverter.Native;
import org.eclipse.jnosql.mapping.semistructured.query.RestrictionExpressionConverter.Stored;
import org.eclipse.jnosql.mapping.semistructured.query.RestrictionExpressionConverter.Temporal;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Logger;

import static org.eclipse.jnosql.communication.semistructured.CriteriaCondition.and;
import static org.eclipse.jnosql.communication.semistructured.CriteriaCondition.or;


/**
 * Converts a {@link jakarta.data.restrict.Restriction} into its internal representation
 * for query construction.
 * <p>
 * This utility is used internally by the query engine to transform domain-specific
 * constraints into a format suitable for building executable queries.
 * Both sides of a predicate may be any expression supported by {@link RestrictionExpressionConverter}, such as
 * attributes, literals, standard functions and arithmetic. A predicate that no communication operand
 * combination can represent fails with {@link UnsupportedOperationException} and is never weakened.
 * </p>
 *
 *
 * @see jakarta.data.restrict.Restriction
 */
public enum RestrictionConverter {
    INSTANCE;

    private static final Logger LOGGER = Logger.getLogger(RestrictionConverter.class.getName());
    private static final String RESTRICTION_UNMATCHABLE = "UNMATCHABLE";
    private static final String RESTRICTION_UNRESTRICTED = "UNRESTRICTED";
    private static final char DEFAULT_ESCAPE = '\\';

    /**
     * Parses a {@link jakarta.data.restrict.Restriction} and attempts to convert it
     * into a {@link CriteriaCondition} based on the provided entity metadata and value converters.
     *
     * <p>This method is used internally to bridge the constraint API and the query
     * execution engine.</p>
     *
     * @param restriction     the user-defined query restriction
     * @param entityMetadata  metadata about the entity being queried, used to resolve attributes
     * @param converters      converters for translating Java types to query-native formats
     * @return an {@code Optional<CriteriaCondition>} if conversion is possible; otherwise, an empty Optional
     * @throws NullPointerException if any of the arguments are {@code null}
     * @throws UnsupportedOperationException if the restriction uses an expression or an expression and constraint
     * combination that cannot be represented
     */
    public Optional<CriteriaCondition> parser(Restriction<?> restriction, EntityMetadata entityMetadata, Converters converters) {
        Objects.requireNonNull(restriction, "restriction is required");
        Objects.requireNonNull(entityMetadata, "entityMetadata is required");
        Objects.requireNonNull(converters, "converters is required");

        LOGGER.fine(() -> "Converter is invoked for restriction " + restriction);

        CriteriaCondition criteriaCondition;
        switch (restriction) {
            case BasicRestriction<?, ?> basicRestriction -> {
                var expressions = new RestrictionExpressionConverter(entityMetadata);
                criteriaCondition = condition(expressions.convert(basicRestriction.expression()),
                        basicRestriction.constraint(), expressions, converters);
            }
            case CompositeRestriction<?> compositeRestriction -> {

                if (isUnmatchable(restriction)) {
                    throw new UnsatisfiableQueryException(
                            "The query restrictions evaluate to an always-false predicate and cannot be "
                                    + "satisfied by NoSQL databases. The query execution was short-circuited: "
                                    + restriction
                    );
                } else if (isUnrestricted(restriction)) {
                    return Optional.empty();
                }
                var negated = compositeRestriction.isNegated();
                // De Morgan: a negated composite negates every child, basic or composite, and swaps AND/OR
                var conditions = compositeRestriction.restrictions()
                        .stream()
                        .map(r -> parser(negated ? r.negate() : r, entityMetadata, converters)
                                .orElseThrow(() -> new UnsupportedOperationException(
                                        "Cannot parse nested composite restriction: " + r)))
                        .toArray(CriteriaCondition[]::new);
                criteriaCondition = switch (compositeRestriction.type()) {
                    case ALL -> negated ? or(conditions) : and(conditions);
                    case ANY -> negated ? and(conditions) : or(conditions);
                };
            }
            default ->
                    throw new UnsupportedOperationException("Unsupported restriction type: " + restriction.getClass().getName());
        }
        return Optional.ofNullable(criteriaCondition);
    }

    private CriteriaCondition condition(Converted subject, Constraint<?> constraint,
                                        RestrictionExpressionConverter expressions, Converters converters) {
        var context = new Context(subject, expressions, converters);
        return switch (constraint) {
            case EqualTo<?> equalTo -> context.comparison(Condition.EQUALS, equalTo.expression());
            case NotEqualTo<?> notEqualTo -> context.comparison(Condition.EQUALS, notEqualTo.expression()).negate();
            case LessThan<?> lessThan -> context.comparison(Condition.LESSER_THAN, lessThan.bound());
            case GreaterThan<?> greaterThan -> context.comparison(Condition.GREATER_THAN, greaterThan.bound());
            case AtLeast<?> atLeast -> context.comparison(Condition.GREATER_EQUALS_THAN, atLeast.bound());
            case AtMost<?> atMost -> context.comparison(Condition.LESSER_EQUALS_THAN, atMost.bound());
            case Between<?> between ->
                    context.collection(Condition.BETWEEN, List.of(between.lowerBound(), between.upperBound()));
            case NotBetween<?> between ->
                    context.collection(Condition.BETWEEN, List.of(between.lowerBound(), between.upperBound())).negate();
            case In<?> in -> context.collection(Condition.IN, in.expressions());
            case NotIn<?> in -> context.collection(Condition.IN, in.expressions()).negate();
            case Like like -> context.like(like.pattern(), like.escape());
            case NotLike like -> context.like(like.pattern(), like.escape()).negate();
            case Null<?> isNull -> context.isNull();
            case NotNull<?> notNull -> context.isNull().negate();
            default -> throw new UnsupportedOperationException("Unexpected value: " + constraint);
        };
    }

    private static boolean isUnrestricted(Restriction<?> r) {
        return RESTRICTION_UNRESTRICTED.equals(r.toString());
    }

    private static boolean isUnmatchable(Restriction<?> r) {
        return RESTRICTION_UNMATCHABLE.equals(r.toString());
    }

    /**
     * The predicate under construction: the converted left expression, which is always the subject of the
     * constraint, and what is needed to convert the other expressions relative to it.
     */
    private record Context(Converted subject, RestrictionExpressionConverter expressions, Converters converters) {

        CriteriaCondition comparison(Condition condition, Expression<?, ?> bound) {
            var other = expressions.convert(bound);
            if (!isStored(subject) && isStored(other)) {
                return CriteriaCondition.of(operand(other, subject), mirror(condition), operand(subject, other));
            }
            requireStored("The comparison " + condition + " has no stored attribute or native function operand");
            return CriteriaCondition.of(operand(subject, other), condition, operand(other, subject));
        }

        CriteriaCondition collection(Condition condition, List<? extends Expression<?, ?>> bounds) {
            requireStored("The condition " + condition + " requires a stored attribute or native function on the left");
            var items = bounds.stream().map(expressions::convert).map(this::item).toList();
            return CriteriaCondition.of(operand(subject, null), condition, new CriteriaOperand.Constant(Value.of(items)));
        }

        CriteriaCondition isNull() {
            requireStored("A null check requires a stored attribute or native function");
            return CriteriaCondition.of(operand(subject, null), Condition.EQUALS,
                    new CriteriaOperand.Constant(Value.ofNull()));
        }

        CriteriaCondition like(Expression<?, ?> pattern, char escape) {
            requireStored("LIKE requires a stored attribute or native function on the left");
            var converted = expressions.convert(pattern);
            if (isStored(converted)) {
                throw new UnsupportedOperationException("LIKE requires an independent pattern, but got: " + pattern);
            }
            if (escape == DEFAULT_ESCAPE) {
                return CriteriaCondition.of(operand(subject, null), Condition.LIKE, operand(converted, subject));
            }
            // a custom escape is only representable as the ESCAPE form of the shared LIKE operation
            var function = expressions.function(ScalarOperation.LIKE.name(),
                    List.of(subject, converted, new LiteralValue(String.valueOf(escape))));
            return CriteriaCondition.of(operand(function, null), Condition.EQUALS,
                    new CriteriaOperand.Constant(Value.of(Boolean.TRUE)));
        }

        private void requireStored(String message) {
            if (!isStored(subject)) {
                throw new UnsupportedOperationException(message + ": " + subject);
            }
        }

        // a value compared with a stored attribute is read as that attribute; anything else is kept as is
        private CriteriaOperand operand(Converted converted, Converted counterpart) {
            return switch (converted) {
                case Stored stored -> new CriteriaOperand.Attribute(stored.name());
                case Native function -> new CriteriaOperand.Function(function.function());
                default -> {
                    var value = value(converted, counterpart);
                    yield new CriteriaOperand.Constant(value instanceof Value lazy ? lazy : Value.of(value));
                }
            };
        }

        private Object item(Converted converted) {
            return switch (converted) {
                case Stored stored -> new ReferenceToken(stored.name());
                case Native function -> Value.of(function.function());
                default -> value(converted, subject);
            };
        }

        private Object value(Converted converted, Converted counterpart) {
            return switch (converted) {
                case LiteralValue literal when counterpart instanceof Stored stored ->
                        ValueConverter.literal(literal.value(), stored.type(), converters, stored.field());
                case LiteralValue literal -> literal.value();
                case Evaluable evaluable -> evaluable.function();
                case Temporal temporal -> Values.get(temporal.kind(), Params.newParams());
                case Stored stored -> throw new IllegalStateException("A stored attribute is not a value: " + stored);
                case Native function -> throw new IllegalStateException("A native function is not a value: " + function);
            };
        }

        private static boolean isStored(Converted converted) {
            return converted instanceof Stored || converted instanceof Native;
        }

        private static Condition mirror(Condition condition) {
            return switch (condition) {
                case GREATER_THAN -> Condition.LESSER_THAN;
                case GREATER_EQUALS_THAN -> Condition.LESSER_EQUALS_THAN;
                case LESSER_THAN -> Condition.GREATER_THAN;
                case LESSER_EQUALS_THAN -> Condition.GREATER_EQUALS_THAN;
                default -> condition;
            };
        }
    }

}
