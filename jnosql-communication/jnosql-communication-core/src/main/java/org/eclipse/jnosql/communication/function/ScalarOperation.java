/*
 *  Copyright (c) 2026 Contributors to the Eclipse Foundation
 *  All rights reserved. This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License 2.0
 *  and Apache License v2.0 which accompanies this distribution.
 *  The Eclipse Public License is available at https://www.eclipse.org/legal/epl-2.0
 *  and the Apache License v2.0 is available at https://www.apache.org/licenses/LICENSE-2.0.
 *  You may elect to redistribute this code under either of these licenses.
 *  Contributors:
 *  Otavio Santana
 */
package org.eclipse.jnosql.communication.function;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The internal operations behind the Jakarta Query scalar operators and the {@code LIKE ... ESCAPE} predicate.
 * <p>
 * They are ordinary functions: they use the same {@link EvaluableFunction} and {@link NativeFunction}
 * representation, the same classification and the same structural validation as {@link StandardFunction}.
 * They are <strong>not</strong> part of the query function-call syntax: a developer writes
 * {@code price * quantity}, never {@code MULTIPLY(price, quantity)}. The query parser produces the
 * corresponding function.
 *
 * <table>
 *   <caption>Operations</caption>
 *   <tr><th>Operation</th><th>Query syntax</th><th>Arguments</th><th>Result</th></tr>
 *   <tr><td>{@link #ADD}</td><td>{@code a + b}</td><td>2</td><td>numeric</td></tr>
 *   <tr><td>{@link #SUBTRACT}</td><td>{@code a - b}</td><td>2</td><td>numeric</td></tr>
 *   <tr><td>{@link #MULTIPLY}</td><td>{@code a * b}</td><td>2</td><td>numeric</td></tr>
 *   <tr><td>{@link #DIVIDE}</td><td>{@code a / b}</td><td>2</td><td>numeric</td></tr>
 *   <tr><td>{@link #NEGATE}</td><td>{@code -a}</td><td>1</td><td>numeric</td></tr>
 *   <tr><td>{@link #POSITIVE}</td><td>{@code +a}</td><td>1</td><td>numeric</td></tr>
 *   <tr><td>{@link #CONCAT}</td><td>{@code a || b}</td><td>2</td><td>string</td></tr>
 *   <tr><td>{@link #LIKE}</td><td>{@code a LIKE b ESCAPE c}</td><td>3</td><td>Boolean</td></tr>
 * </table>
 *
 * <h2>Evaluation policy of JNoSQL</h2>
 * When an operation does not depend on stored records, JNoSQL evaluates it. The Jakarta Query specification
 * leaves the precise numeric behavior to the database and to the Java language, so the policy of JNoSQL is:
 * <ul>
 *   <li><strong>Promotion</strong> follows Java: {@code Byte}, {@code Short} and {@code Integer} produce an
 *   {@code Integer}; with a {@code Long} the result is {@code Long}; with a {@code Float} it is {@code Float};
 *   with a {@code Double} it is {@code Double}. A {@code BigInteger} with an integer produces a
 *   {@code BigInteger}, with a {@code Float} or {@code Double} a {@code Double}. Any operation with a
 *   {@code BigDecimal} produces a {@code BigDecimal}. A numeric operand is never widened further than required.</li>
 *   <li><strong>Overflow</strong> of {@code int} and {@code long} arithmetic is not silent: it fails with
 *   {@link ArithmeticException}, consistently with {@code ABS}.</li>
 *   <li><strong>Division</strong> of two integers is an integer division that truncates toward zero.
 *   An integer or {@code BigDecimal} division by zero fails with {@link ArithmeticException}. A division by zero
 *   of floating-point operands follows IEEE 754 and produces infinity or {@code NaN}, as in Java.
 *   A {@code BigDecimal} division is exact when the quotient has a finite decimal expansion, otherwise it is
 *   rounded with {@link java.math.MathContext#DECIMAL128}.</li>
 *   <li><strong>NaN and infinity</strong> propagate with IEEE 754 semantics and cannot be converted into a
 *   {@code BigDecimal} or a {@code BigInteger}.</li>
 *   <li><strong>Null</strong>: when any operand is null, the result is null. A bound null is not an error.</li>
 *   <li><strong>Types</strong> are strict: there is no string-to-number conversion and no stringification.
 *   Arithmetic requires numbers and {@code CONCAT} and {@code LIKE} require character strings, otherwise
 *   {@link IllegalArgumentException} is raised.</li>
 *   <li><strong>LIKE</strong> matches the whole value lexicographically and is case-sensitive; {@code _} matches
 *   one character, {@code %} any sequence. The escape character, which must be a single character other than
 *   {@code _} or {@code %}, makes the following {@code _}, {@code %} or escape character literal. Any other
 *   escaped character or a trailing escape is an invalid pattern. A null value, pattern or escape produces an
 *   unknown (null) truth value, which is never converted to {@code false}.</li>
 * </ul>
 * A database receiving a {@link NativeFunction} with one of these names applies its own native semantics.
 * Such a function is only executable when the database driver supports it.
 */
public enum ScalarOperation implements FunctionSignature {

    /**
     * Addition, {@code a + b}.
     */
    ADD(ResultType.NUMERIC, ArgumentType.NUMERIC, ArgumentType.NUMERIC),

    /**
     * Subtraction, {@code a - b}.
     */
    SUBTRACT(ResultType.NUMERIC, ArgumentType.NUMERIC, ArgumentType.NUMERIC),

    /**
     * Multiplication, {@code a * b}.
     */
    MULTIPLY(ResultType.NUMERIC, ArgumentType.NUMERIC, ArgumentType.NUMERIC),

    /**
     * Division, {@code a / b}.
     */
    DIVIDE(ResultType.NUMERIC, ArgumentType.NUMERIC, ArgumentType.NUMERIC),

    /**
     * Unary minus, {@code -a}.
     */
    NEGATE(ResultType.NUMERIC, ArgumentType.NUMERIC),

    /**
     * Unary plus, {@code +a}.
     */
    POSITIVE(ResultType.NUMERIC, ArgumentType.NUMERIC),

    /**
     * String concatenation, {@code a || b}.
     */
    CONCAT(ResultType.STRING, ArgumentType.STRING, ArgumentType.STRING),

    /**
     * The pattern matching of {@code value LIKE pattern ESCAPE escape}. When used as a predicate, the function is
     * compared with the Boolean {@code true}.
     */
    LIKE(ResultType.BOOLEAN, ArgumentType.STRING, ArgumentType.STRING, ArgumentType.STRING);

    private final ResultType result;
    private final List<ArgumentType> parameters;

    ScalarOperation(ResultType result, ArgumentType... parameters) {
        this.result = result;
        this.parameters = List.of(parameters);
    }

    @Override
    public List<ArgumentType> parameters() {
        return parameters;
    }

    @Override
    public ResultType result() {
        return result;
    }

    /**
     * Finds an operation by name, ignoring case.
     *
     * @param name the operation name
     * @return the operation, or empty when the name is null or unknown
     */
    public static Optional<ScalarOperation> find(String name) {
        if (name == null) {
            return Optional.empty();
        }
        String normalized = name.toUpperCase(Locale.ROOT);
        for (ScalarOperation operation : values()) {
            if (operation.name().equals(normalized)) {
                return Optional.of(operation);
            }
        }
        return Optional.empty();
    }
}
