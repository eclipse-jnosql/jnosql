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

import jakarta.data.expression.Expression;
import jakarta.data.metamodel.Attribute;
import jakarta.data.spi.expression.function.CurrentDate;
import jakarta.data.spi.expression.function.CurrentDateTime;
import jakarta.data.spi.expression.function.CurrentTime;
import jakarta.data.spi.expression.function.FunctionExpression;
import jakarta.data.spi.expression.function.NumericCast;
import jakarta.data.spi.expression.function.NumericFunctionExpression;
import jakarta.data.spi.expression.function.NumericOperatorExpression;
import jakarta.data.spi.expression.function.TextFunctionExpression;
import jakarta.data.spi.expression.literal.Literal;
import jakarta.data.spi.expression.path.Path;
import org.eclipse.jnosql.communication.function.EvaluableFunction;
import org.eclipse.jnosql.communication.function.FunctionArgument;
import org.eclipse.jnosql.communication.function.NativeFunction;
import org.eclipse.jnosql.communication.function.ScalarOperation;
import org.eclipse.jnosql.communication.function.StandardFunction;
import org.eclipse.jnosql.communication.query.TemporalQueryValue;
import org.eclipse.jnosql.mapping.metadata.EntityMetadata;
import org.eclipse.jnosql.mapping.metadata.FieldMetadata;
import org.eclipse.jnosql.mapping.metadata.FieldParameterMetadata;

import java.util.List;
import java.util.Optional;

/**
 * Translates a Jakarta Data {@link Expression} into the existing communication building blocks, following the
 * same classification as the Jakarta Query conversion: a function that depends on a stored attribute, directly
 * or through any nested argument, is a {@link NativeFunction}; any other function is a lazily evaluated
 * {@link EvaluableFunction}. Nothing is rendered as text or evaluated here.
 * <p>
 * Supported expressions: literals, attributes (including navigable paths), the standard functions
 * {@code ABS}, {@code LENGTH}, {@code LOWER}, {@code UPPER}, {@code LEFT}, {@code RIGHT}, the scalar operations
 * {@code +}, {@code -}, {@code *}, {@code /}, negation and concatenation, and the current date and time.
 * Numeric casts have no communication equivalent and are rejected with {@link UnsupportedOperationException}.
 */
final class RestrictionExpressionConverter {

    private final EntityMetadata entityMetadata;

    RestrictionExpressionConverter(EntityMetadata entityMetadata) {
        this.entityMetadata = entityMetadata;
    }

    /**
     * The converted form of an expression.
     */
    sealed interface Converted {
    }

    /**
     * A stored attribute: the stored field name, the Java type and, when the whole name maps to an entity field,
     * its metadata.
     */
    record Stored(String name, Class<?> type, FieldMetadata field) implements Converted {
    }

    /**
     * A literal whose final form depends on the operand it is compared with.
     */
    record LiteralValue(Object value) implements Converted {
    }

    /**
     * An independent function.
     */
    record Evaluable(EvaluableFunction function) implements Converted {
    }

    /**
     * A function that only the database can execute.
     */
    record Native(NativeFunction function) implements Converted {
    }

    /**
     * A temporal expression resolved from the application clock when it is read.
     */
    record Temporal(TemporalQueryValue kind) implements Converted {
    }

    Converted convert(Expression<?, ?> expression) {
        return switch (expression) {
            case Literal<?> literal -> new LiteralValue(literal.value());
            case CurrentDate<?> date -> new Temporal(TemporalQueryValue.LOCAL_DATE);
            case CurrentTime<?> time -> new Temporal(TemporalQueryValue.LOCAL_TIME);
            case CurrentDateTime<?> dateTime -> new Temporal(TemporalQueryValue.LOCAL_DATETIME);
            case NumericOperatorExpression<?, ?> operator ->
                    function(operatorName(operator), List.of(convert(operator.left()), convert(operator.right())));
            case FunctionExpression<?, ?> function -> function(functionName(function), function.arguments()
                    .stream().map(this::convert).toList());
            case NumericCast<?, ?> cast -> throw new UnsupportedOperationException(
                    "A numeric cast has no equivalent in the communication model: " + cast);
            case Path<?, ?> path -> stored(pathName(path), path.attribute().type());
            case Attribute<?> attribute -> stored(attribute.name(), attribute.type());
            default -> throw new UnsupportedOperationException("The expression " + expression + " is not supported");
        };
    }

    /**
     * Builds the function named by a communication signature from already converted arguments.
     */
    Converted function(String name, List<Converted> arguments) {
        var typed = new FunctionArgument[arguments.size()];
        var runtime = new FunctionArgument[arguments.size()];
        boolean nativeFunction = false;
        for (int index = 0; index < runtime.length; index++) {
            var argument = arguments.get(index);
            nativeFunction |= argument instanceof Stored || argument instanceof Native;
            typed[index] = argument(argument, true);
            runtime[index] = argument(argument, false);
        }
        if (nativeFunction) {
            // the typed form exposes nested result types to the structural validation without evaluating anything
            NativeFunction.of(name, typed);
            return new Native(NativeFunction.of(name, runtime));
        }
        return new Evaluable(EvaluableFunction.of(name, typed));
    }

    private FunctionArgument argument(Converted converted, boolean typed) {
        return switch (converted) {
            case Stored stored -> new FunctionArgument.AttributePath(stored.name());
            case LiteralValue literal -> FunctionArgument.literal(literal.value());
            case Native nested -> new FunctionArgument.NativeArgument(nested.function());
            case Evaluable nested -> typed ? new FunctionArgument.EvaluableArgument(nested.function())
                    : new FunctionArgument.ValueArgument(nested.function());
            case Temporal temporal -> throw new UnsupportedOperationException(
                    "A temporal expression is not supported as a function argument: " + temporal.kind());
        };
    }

    private Stored stored(String name, Class<?> type) {
        Optional<FieldMetadata> field = entityMetadata.fieldMapping(name);
        if (field.isPresent()) {
            return new Stored(field.map(FieldParameterMetadata::name).orElseThrow(), type, field.get());
        }
        int separator = name.indexOf('.');
        if (separator > 0) {
            var root = name.substring(0, separator);
            var mapped = entityMetadata.fieldMapping(root).map(FieldParameterMetadata::name).orElse(root);
            return new Stored(mapped + name.substring(separator), type, null);
        }
        return new Stored(name, type, null);
    }

    private static String pathName(Path<?, ?> path) {
        var attribute = path.attribute().name();
        return switch (path.expression()) {
            case Path<?, ?> parent -> pathName(parent) + "." + attribute;
            case Attribute<?> parent -> parent.name() + "." + attribute;
            case Object other -> throw new UnsupportedOperationException(
                    "The navigable expression " + other + " is not supported");
        };
    }

    private static String functionName(FunctionExpression<?, ?> function) {
        return switch (function.name()) {
            case NumericFunctionExpression.ABS -> StandardFunction.ABS.name();
            case NumericFunctionExpression.LENGTH -> StandardFunction.LENGTH.name();
            case NumericFunctionExpression.NEG -> ScalarOperation.NEGATE.name();
            case TextFunctionExpression.UPPER -> StandardFunction.UPPER.name();
            case TextFunctionExpression.LOWER -> StandardFunction.LOWER.name();
            case TextFunctionExpression.LEFT -> StandardFunction.LEFT.name();
            case TextFunctionExpression.RIGHT -> StandardFunction.RIGHT.name();
            case TextFunctionExpression.CONCAT -> ScalarOperation.CONCAT.name();
            default -> throw new UnsupportedOperationException("The function " + function.name()
                    + " has no equivalent in the communication model");
        };
    }

    private static String operatorName(NumericOperatorExpression<?, ?> expression) {
        return switch (expression.operator()) {
            case PLUS -> ScalarOperation.ADD.name();
            case MINUS -> ScalarOperation.SUBTRACT.name();
            case TIMES -> ScalarOperation.MULTIPLY.name();
            case DIVIDE -> ScalarOperation.DIVIDE.name();
        };
    }
}
