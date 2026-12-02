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

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;

/**
 * The numeric evaluation of the {@link ScalarOperation arithmetic operations}, with Java numeric promotion.
 */
final class Arithmetic {

    private enum Kind {
        INT, LONG, BIG_INTEGER, FLOAT, DOUBLE, BIG_DECIMAL
    }

    private Arithmetic() {
    }

    static Number binary(ScalarOperation operation, Number left, Number right) {
        try {
            return switch (promote(kind(left), kind(right))) {
                case INT -> integer(operation, left.intValue(), right.intValue());
                case LONG -> integer(operation, left.longValue(), right.longValue());
                case BIG_INTEGER -> bigInteger(operation, toBigInteger(left), toBigInteger(right));
                case FLOAT -> decimal(operation, left.floatValue(), right.floatValue());
                case DOUBLE -> decimal(operation, left.doubleValue(), right.doubleValue());
                case BIG_DECIMAL -> bigDecimal(operation, toBigDecimal(left), toBigDecimal(right));
            };
        } catch (ArithmeticException exp) {
            throw failure("Cannot evaluate " + operation + "(" + left + ", " + right + "): " + exp.getMessage(), exp);
        }
    }

    static Number unary(ScalarOperation operation, Number value) {
        boolean negate = operation == ScalarOperation.NEGATE;
        try {
            return switch (kind(value)) {
                case INT -> negate ? Math.negateExact(value.intValue()) : (Number) value.intValue();
                case LONG -> negate ? Math.negateExact(value.longValue()) : value;
                case BIG_INTEGER -> negate ? ((BigInteger) value).negate() : value;
                case FLOAT -> negate ? -value.floatValue() : value;
                case DOUBLE -> negate ? -value.doubleValue() : value;
                case BIG_DECIMAL -> negate ? ((BigDecimal) value).negate() : value;
            };
        } catch (ArithmeticException exp) {
            throw failure("Cannot evaluate " + operation + "(" + value + "): " + exp.getMessage(), exp);
        }
    }

    private static ArithmeticException failure(String message, ArithmeticException cause) {
        var failure = new ArithmeticException(message);
        failure.initCause(cause);
        return failure;
    }

    private static Kind kind(Number number) {
        if (number instanceof Byte || number instanceof Short || number instanceof Integer) {
            return Kind.INT;
        }
        if (number instanceof Long) {
            return Kind.LONG;
        }
        if (number instanceof BigInteger) {
            return Kind.BIG_INTEGER;
        }
        if (number instanceof Float) {
            return Kind.FLOAT;
        }
        if (number instanceof Double) {
            return Kind.DOUBLE;
        }
        if (number instanceof BigDecimal) {
            return Kind.BIG_DECIMAL;
        }
        throw new IllegalArgumentException("Unsupported number type: " + number.getClass().getName());
    }

    private static Kind promote(Kind left, Kind right) {
        if (left == Kind.BIG_DECIMAL || right == Kind.BIG_DECIMAL) {
            return Kind.BIG_DECIMAL;
        }
        if (left == Kind.DOUBLE || right == Kind.DOUBLE) {
            return Kind.DOUBLE;
        }
        if (left == Kind.BIG_INTEGER || right == Kind.BIG_INTEGER) {
            return left == Kind.FLOAT || right == Kind.FLOAT ? Kind.DOUBLE : Kind.BIG_INTEGER;
        }
        if (left == Kind.FLOAT || right == Kind.FLOAT) {
            return Kind.FLOAT;
        }
        return left == Kind.LONG || right == Kind.LONG ? Kind.LONG : Kind.INT;
    }

    private static Integer integer(ScalarOperation operation, int left, int right) {
        return switch (operation) {
            case ADD -> Math.addExact(left, right);
            case SUBTRACT -> Math.subtractExact(left, right);
            case MULTIPLY -> Math.multiplyExact(left, right);
            default -> {
                if (left == Integer.MIN_VALUE && right == -1) {
                    throw new ArithmeticException("integer overflow");
                }
                yield left / right;
            }
        };
    }

    private static Long integer(ScalarOperation operation, long left, long right) {
        return switch (operation) {
            case ADD -> Math.addExact(left, right);
            case SUBTRACT -> Math.subtractExact(left, right);
            case MULTIPLY -> Math.multiplyExact(left, right);
            default -> {
                if (left == Long.MIN_VALUE && right == -1) {
                    throw new ArithmeticException("long overflow");
                }
                yield left / right;
            }
        };
    }

    private static BigInteger bigInteger(ScalarOperation operation, BigInteger left, BigInteger right) {
        return switch (operation) {
            case ADD -> left.add(right);
            case SUBTRACT -> left.subtract(right);
            case MULTIPLY -> left.multiply(right);
            default -> left.divide(right);
        };
    }

    private static Float decimal(ScalarOperation operation, float left, float right) {
        return switch (operation) {
            case ADD -> left + right;
            case SUBTRACT -> left - right;
            case MULTIPLY -> left * right;
            default -> left / right;
        };
    }

    private static Double decimal(ScalarOperation operation, double left, double right) {
        return switch (operation) {
            case ADD -> left + right;
            case SUBTRACT -> left - right;
            case MULTIPLY -> left * right;
            default -> left / right;
        };
    }

    private static BigDecimal bigDecimal(ScalarOperation operation, BigDecimal left, BigDecimal right) {
        return switch (operation) {
            case ADD -> left.add(right);
            case SUBTRACT -> left.subtract(right);
            case MULTIPLY -> left.multiply(right);
            default -> divide(left, right);
        };
    }

    // exact when the quotient is finite, otherwise rounded to 34 digits
    private static BigDecimal divide(BigDecimal left, BigDecimal right) {
        try {
            return left.divide(right);
        } catch (ArithmeticException exp) {
            if (right.signum() == 0) {
                throw exp;
            }
            return left.divide(right, MathContext.DECIMAL128);
        }
    }

    private static BigInteger toBigInteger(Number number) {
        return number instanceof BigInteger value ? value : BigInteger.valueOf(number.longValue());
    }

    private static BigDecimal toBigDecimal(Number number) {
        if (number instanceof BigDecimal value) {
            return value;
        }
        if (number instanceof BigInteger value) {
            return new BigDecimal(value);
        }
        if (number instanceof Float || number instanceof Double) {
            double value = number.doubleValue();
            if (Double.isNaN(value) || Double.isInfinite(value)) {
                throw new ArithmeticException("NaN and infinity cannot be combined with a BigDecimal");
            }
            return number instanceof Float ? new BigDecimal(number.toString()) : BigDecimal.valueOf(value);
        }
        return BigDecimal.valueOf(number.longValue());
    }
}
