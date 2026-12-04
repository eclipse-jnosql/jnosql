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

import jakarta.data.constraint.Like;
import jakarta.data.constraint.NotLike;
import jakarta.data.expression.TemporalExpression;
import jakarta.data.expression.TextExpression;
import jakarta.data.metamodel.NumericAttribute;
import jakarta.data.metamodel.TemporalAttribute;
import jakarta.data.metamodel.TextAttribute;
import jakarta.data.restrict.Restrict;
import jakarta.data.restrict.Restriction;
import jakarta.data.spi.expression.function.NumericCast;
import jakarta.data.spi.expression.literal.NumericLiteral;
import jakarta.data.spi.expression.literal.StringLiteral;
import jakarta.inject.Inject;
import org.assertj.core.api.SoftAssertions;
import org.eclipse.jnosql.communication.Condition;
import org.eclipse.jnosql.communication.QueryException;
import org.eclipse.jnosql.communication.ReferenceToken;
import org.eclipse.jnosql.communication.Value;
import org.eclipse.jnosql.communication.function.EvaluableFunction;
import org.eclipse.jnosql.communication.function.FunctionArgument;
import org.eclipse.jnosql.communication.function.NativeFunction;
import org.eclipse.jnosql.communication.semistructured.CriteriaCondition;
import org.eclipse.jnosql.communication.semistructured.CriteriaOperand;
import org.eclipse.jnosql.mapping.core.Converters;
import org.eclipse.jnosql.mapping.metadata.EntitiesMetadata;
import org.eclipse.jnosql.mapping.metadata.EntityMetadata;
import org.eclipse.jnosql.mapping.reflection.Reflections;
import org.eclipse.jnosql.mapping.reflection.spi.ReflectionEntityMetadataExtension;
import org.eclipse.jnosql.mapping.semistructured.EntityConverter;
import org.eclipse.jnosql.mapping.semistructured.MockProducer;
import org.eclipse.jnosql.mapping.semistructured.entities.Address;
import org.eclipse.jnosql.mapping.semistructured.entities.Money;
import org.eclipse.jnosql.mapping.semistructured.entities.Person;
import org.eclipse.jnosql.mapping.semistructured.entities.Worker;
import org.jboss.weld.junit5.auto.AddExtensions;
import org.jboss.weld.junit5.auto.AddPackages;
import org.jboss.weld.junit5.auto.EnableAutoWeld;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@EnableAutoWeld
@AddPackages(value = {Converters.class, EntityConverter.class})
@AddPackages(MockProducer.class)
@AddPackages(Reflections.class)
@AddExtensions({ReflectionEntityMetadataExtension.class})
@DisplayName("Jakarta Data restriction expressions")
class RestrictionExpressionConverterTest {

    private static final TextAttribute<Person> NAME = TextAttribute.of(Person.class, "name");
    private static final TextAttribute<Person> FIRST_NAME = TextAttribute.of(Person.class, "firstName");
    private static final TextAttribute<Person> LAST_NAME = TextAttribute.of(Person.class, "lastName");
    private static final NumericAttribute<Person, Integer> AGE = NumericAttribute.of(Person.class, "age", Integer.class);
    private static final NumericAttribute<Person, Integer> STOCK = NumericAttribute.of(Person.class, "stock", Integer.class);
    private static final NumericAttribute<Person, Integer> MINIMUM_STOCK =
            NumericAttribute.of(Person.class, "minimumStock", Integer.class);
    private static final NumericAttribute<Person, BigDecimal> QUANTITY =
            NumericAttribute.of(Person.class, "quantity", BigDecimal.class);
    private static final NumericAttribute<Person, BigDecimal> PRICE =
            NumericAttribute.of(Person.class, "price", BigDecimal.class);
    private static final NumericAttribute<Person, BigDecimal> INCOME =
            NumericAttribute.of(Person.class, "income", BigDecimal.class);
    private static final NumericAttribute<Person, BigDecimal> EXPENSES =
            NumericAttribute.of(Person.class, "expenses", BigDecimal.class);
    private static final NumericAttribute<Person, Long> ID = NumericAttribute.of(Person.class, "id", Long.class);

    @Inject
    private EntitiesMetadata entities;

    @Inject
    private Converters converters;

    private CriteriaCondition parse(Restriction<?> restriction) {
        return parse(restriction, entities.get(Person.class));
    }

    private CriteriaCondition parse(Restriction<?> restriction, EntityMetadata metadata) {
        return RestrictionConverter.INSTANCE.parser(restriction, metadata, converters).orElseThrow();
    }

    private static NativeFunction function(CriteriaOperand operand) {
        return ((CriteriaOperand.Function) operand).function();
    }

    private static Object constant(CriteriaOperand operand) {
        return ((CriteriaOperand.Constant) operand).value().get();
    }

    private static FunctionArgument.AttributePath attribute(String name) {
        return new FunctionArgument.AttributePath(name);
    }

    @SuppressWarnings("unchecked")
    private static List<CriteriaCondition> children(CriteriaCondition condition) {
        return (List<CriteriaCondition>) condition.element().value().get();
    }

    @Nested
    @DisplayName("When a native function is a predicate operand")
    class WhenNativeFunction {

        @Test
        @DisplayName("UPPER(name) = 'JAVA'")
        void shouldUpper() {
            var condition = parse(NAME.upper().equalTo("JAVA"));
            SoftAssertions.assertSoftly(soft -> {
                soft.assertThat(condition.condition()).isEqualTo(Condition.EQUALS);
                soft.assertThat(condition.isNative()).isTrue();
                soft.assertThat(function(condition.leftOperand()).name()).isEqualTo("UPPER");
                soft.assertThat(function(condition.leftOperand()).arguments()).containsExactly(attribute("name"));
                soft.assertThat(constant(condition.rightOperand())).isEqualTo("JAVA");
            });
        }

        @Test
        @DisplayName("LENGTH(name) > 5")
        void shouldLength() {
            var condition = parse(NAME.length().greaterThan(5));
            SoftAssertions.assertSoftly(soft -> {
                soft.assertThat(condition.condition()).isEqualTo(Condition.GREATER_THAN);
                soft.assertThat(function(condition.leftOperand()).name()).isEqualTo("LENGTH");
                soft.assertThat(function(condition.leftOperand()).arguments()).containsExactly(attribute("name"));
                soft.assertThat(constant(condition.rightOperand())).isEqualTo(5);
            });
        }

        @Test
        @DisplayName("ABS(price) >= 100 keeps the numeric literal untouched")
        void shouldAbs() {
            var condition = parse(PRICE.abs().greaterThanEqual(BigDecimal.valueOf(100)));
            SoftAssertions.assertSoftly(soft -> {
                soft.assertThat(condition.condition()).isEqualTo(Condition.GREATER_EQUALS_THAN);
                soft.assertThat(function(condition.leftOperand()).name()).isEqualTo("ABS");
                soft.assertThat(constant(condition.rightOperand())).isEqualTo(BigDecimal.valueOf(100));
            });
        }

        @ParameterizedTest(name = "{0}")
        @EnumSource(value = Side.class)
        @DisplayName("LOWER, LEFT and RIGHT keep the argument order")
        void shouldKeepArguments(Side side) {
            var restriction = switch (side) {
                case LOWER -> NAME.lower().equalTo("java");
                case LEFT -> NAME.left(3).equalTo("jav");
                case RIGHT -> NAME.right(3).equalTo("ava");
            };
            var function = function(parse(restriction).leftOperand());
            assertThat(function.name()).isEqualTo(side.name());
            if (side == Side.LOWER) {
                assertThat(function.arguments()).containsExactly(attribute("name"));
            } else {
                assertThat(function.arguments()).containsExactly(attribute("name"), FunctionArgument.literal(3));
            }
        }

        @Test
        @DisplayName("UPPER(firstName) = UPPER(lastName) has native operands on both sides")
        void shouldCompareFunctions() {
            var condition = parse(FIRST_NAME.upper().equalTo(LAST_NAME.upper()));
            SoftAssertions.assertSoftly(soft -> {
                soft.assertThat(function(condition.leftOperand()).arguments()).containsExactly(attribute("firstName"));
                soft.assertThat(function(condition.rightOperand()).name()).isEqualTo("UPPER");
                soft.assertThat(function(condition.rightOperand()).arguments()).containsExactly(attribute("lastName"));
            });
        }

        @Test
        @DisplayName("firstName || ' ' || lastName = 'John Smith'")
        void shouldConcat() {
            var condition = parse(FIRST_NAME.append(" ").append(LAST_NAME).equalTo("John Smith"));
            var concat = function(condition.leftOperand());
            SoftAssertions.assertSoftly(soft -> {
                soft.assertThat(concat.name()).isEqualTo("CONCAT");
                soft.assertThat(concat.arguments().get(0)).isEqualTo(attribute("lastName"));
                var inner = ((FunctionArgument.NativeArgument) concat.arguments().get(1)).function();
                soft.assertThat(inner.name()).isEqualTo("CONCAT");
                soft.assertThat(inner.arguments()).containsExactly(attribute("firstName"), FunctionArgument.literal(" "));
                soft.assertThat(constant(condition.rightOperand())).isEqualTo("John Smith");
            });
        }

        @Test
        @DisplayName("An independent function inside a native function stays a lazy value")
        void shouldKeepIndependentNested() {
            var condition = parse(NAME.append(StringLiteral.of("x").upper()).equalTo("ax"));
            var argument = function(condition.leftOperand()).arguments().get(0);
            assertThat(argument).isInstanceOf(FunctionArgument.ValueArgument.class);
            var value = ((FunctionArgument.ValueArgument) argument).value();
            assertThat(value).isInstanceOf(EvaluableFunction.class);
            assertThat(value.get()).isEqualTo("X");
        }
    }

    enum Side {
        LOWER, LEFT, RIGHT
    }

    @Nested
    @DisplayName("When arithmetic is a predicate operand")
    class WhenArithmetic {

        @Test
        @DisplayName("price * quantity > 1000")
        void shouldMultiply() {
            var condition = parse(PRICE.times(QUANTITY).greaterThan(BigDecimal.valueOf(1000)));
            var multiply = function(condition.leftOperand());
            SoftAssertions.assertSoftly(soft -> {
                soft.assertThat(multiply.name()).isEqualTo("MULTIPLY");
                soft.assertThat(multiply.arguments()).containsExactly(attribute("price"), attribute("quantity"));
            });
        }

        @ParameterizedTest(name = "{0}")
        @EnumSource(Operation.class)
        @DisplayName("Each binary operator maps to its scalar operation, keeping the operand order")
        void shouldMapOperators(Operation operation) {
            var restriction = switch (operation) {
                case ADD -> INCOME.plus(EXPENSES).greaterThan(BigDecimal.ONE);
                case SUBTRACT -> INCOME.minus(EXPENSES).greaterThan(BigDecimal.ONE);
                case MULTIPLY -> INCOME.times(EXPENSES).greaterThan(BigDecimal.ONE);
                case DIVIDE -> INCOME.dividedBy(EXPENSES).greaterThan(BigDecimal.ONE);
            };
            var function = function(parse(restriction).leftOperand());
            assertThat(function.name()).isEqualTo(operation.name());
            assertThat(function.arguments()).containsExactly(attribute("income"), attribute("expenses"));
        }

        @Test
        @DisplayName("Literal on the left of the operator: subtractedFrom and dividedInto")
        void shouldKeepLiteralOnTheLeft() {
            var subtract = function(parse(INCOME.subtractedFrom(BigDecimal.TEN).greaterThan(BigDecimal.ONE))
                    .leftOperand());
            var divide = function(parse(INCOME.dividedInto(BigDecimal.TEN).greaterThan(BigDecimal.ONE))
                    .leftOperand());
            assertThat(subtract.name()).isEqualTo("SUBTRACT");
            assertThat(subtract.arguments()).containsExactly(FunctionArgument.literal(BigDecimal.TEN), attribute("income"));
            assertThat(divide.name()).isEqualTo("DIVIDE");
            assertThat(divide.arguments()).containsExactly(FunctionArgument.literal(BigDecimal.TEN), attribute("income"));
        }

        @Test
        @DisplayName("ABS(income - expenses) > 100 nests the native function")
        void shouldNest() {
            var condition = parse(INCOME.minus(EXPENSES).abs().greaterThan(BigDecimal.valueOf(100)));
            var abs = function(condition.leftOperand());
            var subtract = ((FunctionArgument.NativeArgument) abs.arguments().getFirst()).function();
            SoftAssertions.assertSoftly(soft -> {
                soft.assertThat(abs.name()).isEqualTo("ABS");
                soft.assertThat(subtract.name()).isEqualTo("SUBTRACT");
                soft.assertThat(subtract.arguments()).containsExactly(attribute("income"), attribute("expenses"));
            });
        }

        @Test
        @DisplayName("-price is NEGATE")
        void shouldNegate() {
            var function = function(parse(PRICE.negated().lessThan(BigDecimal.ZERO)).leftOperand());
            assertThat(function.name()).isEqualTo("NEGATE");
            assertThat(function.arguments()).containsExactly(attribute("price"));
        }

        @Test
        @DisplayName("An arithmetic literal is an independent function evaluated by the shared evaluator")
        void shouldEvaluateIndependentArithmetic() {
            var condition = parse(AGE.greaterThan(NumericLiteral.of(10).negated().abs()));
            assertThat(condition.isNative()).isFalse();
            assertThat(condition.element().name()).isEqualTo("age");
            assertThat(condition.element().value()).isInstanceOf(EvaluableFunction.class);
            assertThat(condition.element().get()).isEqualTo(10);
        }
    }

    enum Operation {
        ADD, SUBTRACT, MULTIPLY, DIVIDE
    }

    @Nested
    @DisplayName("When attributes are compared")
    class WhenAttributes {

        @Test
        @DisplayName("stock < minimumStock is a reference to the other attribute")
        void shouldCompareAttributes() {
            var condition = parse(STOCK.lessThan(MINIMUM_STOCK));
            assertThat(condition.isNative()).isFalse();
            assertThat(condition.condition()).isEqualTo(Condition.LESSER_THAN);
            assertThat(condition.element().name()).isEqualTo("stock");
            assertThat(condition.element().value().get()).isEqualTo(new ReferenceToken("minimumStock"));
        }

        @Test
        @DisplayName("Stored names are mapped on both sides")
        void shouldMapBothSides() {
            var condition = parse(ID.equalTo(ID));
            assertThat(condition.element().name()).isEqualTo("_id");
            assertThat(condition.element().value().get()).isEqualTo(new ReferenceToken("_id"));
        }

        @Test
        @DisplayName("A function on the left of an attribute is mirrored")
        void shouldMirror() {
            @SuppressWarnings({"unchecked", "rawtypes"})
            Restriction<Person> restriction = ((jakarta.data.expression.ComparableExpression) NumericLiteral.of(10).negated())
                    .lessThan((jakarta.data.expression.ComparableExpression) AGE);
            var condition = parse(restriction);
            assertThat(condition.condition()).isEqualTo(Condition.GREATER_THAN);
            assertThat(condition.element().name()).isEqualTo("age");
            assertThat(condition.element().get()).isEqualTo(-10);
        }

        @Test
        @DisplayName("An attribute compared with a native function on the right")
        void shouldCompareWithNativeOnTheRight() {
            var condition = parse(NAME.equalTo(LAST_NAME.upper()));
            assertThat(condition.leftOperand()).isEqualTo(new CriteriaOperand.Attribute("name"));
            assertThat(function(condition.rightOperand()).name()).isEqualTo("UPPER");
        }

        @Test
        @DisplayName("A navigable attribute path is a dotted stored name")
        void shouldNavigate() {
            var contact = jakarta.data.metamodel.NavigableAttribute.of(Person.class, "contact", Object.class);
            var city = contact.navigate(TextAttribute.<Object>of(Object.class, "city"));
            var condition = parse(city.upper().equalTo("LISBON"));
            assertThat(function(condition.leftOperand()).arguments()).containsExactly(attribute("contact.city"));
            assertThat(parse(city.equalTo("Lisbon")).element().name()).isEqualTo("contact.city");
        }
    }

    @Nested
    @DisplayName("When the constraint is not a comparison")
    class WhenConstraints {

        @Test
        @DisplayName("BETWEEN and NOT BETWEEN over a function")
        void shouldBetween() {
            var between = parse(NAME.length().between(2, 5));
            var notBetween = parse(NAME.length().notBetween(2, 5));
            assertThat(between.condition()).isEqualTo(Condition.BETWEEN);
            assertThat(function(between.leftOperand()).name()).isEqualTo("LENGTH");
            assertThat(constant(between.rightOperand())).isEqualTo(List.of(2, 5));
            assertThat(notBetween.condition()).isEqualTo(Condition.NOT);
            assertThat(notBetween.element().get(CriteriaCondition.class)).isEqualTo(between);
        }

        @Test
        @DisplayName("IN and NOT IN over a function")
        void shouldIn() {
            var in = parse(NAME.upper().in("A", "B"));
            var notIn = parse(NAME.upper().notIn("A", "B"));
            assertThat(in.condition()).isEqualTo(Condition.IN);
            assertThat(function(in.leftOperand()).name()).isEqualTo("UPPER");
            assertThat(constant(in.rightOperand())).isEqualTo(List.of("A", "B"));
            assertThat(notIn.condition()).isEqualTo(Condition.NOT);
        }

        @Test
        @DisplayName("IN keeps attributes as references")
        void shouldInAttributes() {
            var condition = parse(NAME.in(FIRST_NAME, LAST_NAME));
            assertThat(constant(condition.rightOperand())).isEqualTo(
                    List.of(new ReferenceToken("firstName"), new ReferenceToken("lastName")));
        }

        @Test
        @DisplayName("LIKE and NOT LIKE over a function use the plain LIKE with the default escape")
        void shouldLike() {
            var like = parse(NAME.upper().like("J%"));
            var notLike = parse(NAME.upper().notLike("J%"));
            assertThat(like.condition()).isEqualTo(Condition.LIKE);
            assertThat(function(like.leftOperand()).name()).isEqualTo("UPPER");
            assertThat(constant(like.rightOperand())).isEqualTo("J%");
            assertThat(notLike.condition()).isEqualTo(Condition.NOT);
        }

        @Test
        @DisplayName("A custom escape is the ESCAPE form of the shared LIKE operation")
        void shouldLikeWithEscape() {
            var like = parse(NAME.like("J!%%", '%', '_', '!'));
            var notLike = parse(NAME.notLike("J!%%", '%', '_', '!'));
            var function = function(like.leftOperand());
            assertThat(like.condition()).isEqualTo(Condition.EQUALS);
            assertThat(function.name()).isEqualTo("LIKE");
            assertThat(function.arguments()).hasSize(3);
            assertThat(function.arguments().getFirst()).isEqualTo(attribute("name"));
            assertThat(function.arguments().get(2)).isEqualTo(FunctionArgument.literal("!"));
            assertThat(constant(like.rightOperand())).isEqualTo(true);
            assertThat(notLike.condition()).isEqualTo(Condition.NOT);
        }

        @Test
        @DisplayName("NULL and NOT NULL over a function")
        void shouldNull() {
            var isNull = parse(NAME.upper().isNull());
            var notNull = parse(NAME.upper().notNull());
            assertThat(isNull.condition()).isEqualTo(Condition.EQUALS);
            assertThat(function(isNull.leftOperand()).name()).isEqualTo("UPPER");
            assertThat(((CriteriaOperand.Constant) isNull.rightOperand()).value().isNull()).isTrue();
            assertThat(notNull.condition()).isEqualTo(Condition.NOT);
        }

        @Test
        @DisplayName("Literal constraints over a plain attribute are unchanged")
        void shouldKeepPlainAttribute() {
            var condition = parse(NAME.like("J%"));
            assertThat(condition.isNative()).isFalse();
            assertThat(condition.condition()).isEqualTo(Condition.LIKE);
            assertThat(condition.element().get()).isEqualTo("J%");
        }
    }

    @Nested
    @DisplayName("When temporal expressions are used")
    class WhenTemporal {

        @Test
        @DisplayName("The current date, time and date time are resolved lazily as java.time values")
        void shouldResolveTemporal() {
            var date = TemporalAttribute.of(Person.class, "birthday", LocalDate.class);
            var time = TemporalAttribute.of(Person.class, "alarm", LocalTime.class);
            var dateTime = TemporalAttribute.of(Person.class, "createdAt", LocalDateTime.class);
            assertThat(parse(date.lessThan(TemporalExpression.localDate())).element().get()).isInstanceOf(LocalDate.class);
            assertThat(parse(time.lessThan(TemporalExpression.localTime())).element().get()).isInstanceOf(LocalTime.class);
            assertThat(parse(dateTime.lessThan(TemporalExpression.localDateTime())).element().get())
                    .isInstanceOf(LocalDateTime.class);
        }
    }

    @Nested
    @DisplayName("When a mapped nested path is restricted")
    class WhenTheNestedPathIsMapped {

        private final TextAttribute<Address> plusFour = TextAttribute.of(Address.class, "zipCode.plusFour");

        @Test
        @DisplayName("Should keep the parent path in a comparison")
        void shouldKeepParentPathInComparison() {
            // Given
            var metadata = entities.get(Address.class);

            // When
            var condition = parse(plusFour.equalTo("1234"), metadata);

            // Then
            assertSoftly(softly -> {
                softly.assertThat(condition.element().name()).as("stored name").isEqualTo("zipCode.plusFour");
                softly.assertThat(condition.element().get()).as("literal").isEqualTo("1234");
            });
        }

        @Test
        @DisplayName("Should keep the parent path in function arguments")
        void shouldKeepParentPathInFunction() {
            // Given
            var metadata = entities.get(Address.class);

            // When
            var condition = parse(plusFour.upper().equalTo("1234"), metadata);

            // Then
            assertSoftly(softly -> {
                softly.assertThat(function(condition.leftOperand()).arguments())
                        .as("function arguments").containsExactly(attribute("zipCode.plusFour"));
                softly.assertThat(constant(condition.rightOperand())).as("literal").isEqualTo("1234");
            });
        }

        @Test
        @DisplayName("Should keep the parent path when compared with another attribute")
        void shouldKeepParentPathInReference() {
            // Given
            var metadata = entities.get(Address.class);
            var zip = TextAttribute.of(Address.class, "zipCode.zip");

            // When
            var condition = parse(plusFour.equalTo(zip), metadata);

            // Then
            assertSoftly(softly -> {
                softly.assertThat(condition.element().name()).as("stored name").isEqualTo("zipCode.plusFour");
                softly.assertThat(condition.element().get()).as("reference")
                        .isEqualTo(new ReferenceToken("zipCode.zip"));
            });
        }
    }

    @Nested
    @DisplayName("When attributes are mapped")
    class WhenMapping {

        @Test
        @DisplayName("The identifier and function arguments use the stored names, literals are never renamed")
        void shouldMapNames() {
            var text = TextAttribute.of(Person.class, "id");
            var condition = parse(text.append("id").equalTo("id"));
            assertThat(function(condition.leftOperand()).arguments())
                    .containsExactly(attribute("_id"), FunctionArgument.literal("id"));
            assertThat(constant(condition.rightOperand())).isEqualTo("id");
        }

        @Test
        @DisplayName("The attribute converter is applied to a literal compared with the attribute only")
        void shouldConvertOnlyTheAttribute() {
            var workers = entities.get(Worker.class);
            var salary = jakarta.data.metamodel.BasicAttribute.of(Worker.class, "salary", Money.class);
            var plain = parse(salary.equalTo(new Money("USD", BigDecimal.valueOf(100))), workers);
            var amount = NumericAttribute.of(Worker.class, "salary", BigDecimal.class);
            var function = parse(amount.abs().greaterThan(BigDecimal.TEN), workers);
            SoftAssertions.assertSoftly(soft -> {
                soft.assertThat(plain.element().name()).isEqualTo("money");
                soft.assertThat(plain.element().get()).isEqualTo("USD 100");
                soft.assertThat(function(function.leftOperand()).arguments()).containsExactly(attribute("money"));
                soft.assertThat(constant(function.rightOperand())).isEqualTo(BigDecimal.TEN);
            });
        }

        @Test
        @DisplayName("The literal is read as the attribute type when there is no converter")
        void shouldReadAsAttributeType() {
            assertThat(parse(AGE.equalTo(10)).element().get()).isEqualTo(10);
        }
    }

    @Nested
    @DisplayName("When the combination is not supported")
    class WhenUnsupported {

        @Test
        @DisplayName("A numeric cast has no communication equivalent")
        void shouldRejectCast() {
            var cast = NumericCast.of(AGE, Long.class);
            assertThatThrownBy(() -> parse(cast.greaterThan(1L)))
                    .isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        @DisplayName("Comparing two independent expressions is rejected, never evaluated")
        void shouldRejectIndependentComparison() {
            var restriction = NumericLiteral.of(1).equalTo(NumericLiteral.of(1));
            assertThatThrownBy(() -> parse(restriction)).isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        @DisplayName("An independent expression with IN is rejected")
        void shouldRejectIndependentIn() {
            assertThatThrownBy(() -> parse(StringLiteral.of("a").upper().in("A")))
                    .isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        @DisplayName("LIKE with a pattern that depends on stored data is rejected")
        void shouldRejectStoredPattern() {
            var restriction = NAME.like(Like.pattern((TextExpression<?>) LAST_NAME, '\\'));
            assertThatThrownBy(() -> parse(restriction)).isInstanceOf(UnsupportedOperationException.class);
            var notLike = jakarta.data.restrict.BasicRestriction.of(NAME, NotLike.pattern(LAST_NAME.upper(), '\\'));
            assertThatThrownBy(() -> parse(notLike)).isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        @DisplayName("Communication validation still applies to function arguments")
        void shouldKeepValidation() {
            assertThatThrownBy(() -> parse(NAME.left(-1).equalTo("a")))
                    .isInstanceOfAny(IllegalArgumentException.class, QueryException.class);
        }
    }

    @Nested
    @DisplayName("When restrictions are composed")
    class WhenComposite {

        private final Restriction<Person> upper = NAME.upper().equalTo("JAVA");
        private final Restriction<Person> stock = STOCK.lessThan(MINIMUM_STOCK);
        private final Restriction<Person> total = PRICE.times(QUANTITY)
                .greaterThan(BigDecimal.valueOf(1000));

        @Test
        @DisplayName("UPPER(name) = 'JAVA' AND (stock < minimumStock OR price * quantity > 1000)")
        void shouldCompose() {
            var condition = parse(Restrict.all(upper, Restrict.any(stock, total)));
            var parts = children(condition);
            assertThat(condition.condition()).isEqualTo(Condition.AND);
            assertThat(parts).hasSize(2);
            assertThat(function(parts.getFirst().leftOperand()).name()).isEqualTo("UPPER");
            assertThat(parts.get(1).condition()).isEqualTo(Condition.OR);
            var or = children(parts.get(1));
            assertThat(or.getFirst().element().get()).isEqualTo(new ReferenceToken("minimumStock"));
            assertThat(function(or.get(1).leftOperand()).name()).isEqualTo("MULTIPLY");
        }

        @Test
        @DisplayName("Negation applies De Morgan to basic and composite children")
        void shouldNegate() {
            var condition = parse(Restrict.all(upper, Restrict.any(stock, total)).negate());
            var parts = children(condition);
            assertThat(condition.condition()).isEqualTo(Condition.OR);
            assertThat(parts).hasSize(2);
            assertThat(parts.getFirst().condition()).isEqualTo(Condition.NOT);
            assertThat(parts.getFirst().element().get(CriteriaCondition.class)).isEqualTo(parse(upper));
            assertThat(parts.get(1).condition()).isEqualTo(Condition.AND);
            var and = children(parts.get(1));
            assertThat(and.get(0)).isEqualTo(parse(stock.negate()));
            assertThat(and.get(1)).isEqualTo(parse(total.negate()));
        }

        @Test
        @DisplayName("Negating a negated composite restores the original structure")
        void shouldDoubleNegate() {
            var original = Restrict.all(upper, Restrict.any(stock, total));
            assertThat(parse(original.negate().negate())).isEqualTo(parse(original));
        }
    }

    @Nested
    @DisplayName("When compared with the equivalent Jakarta Query")
    class WhenEquivalentToQuery {

        private CriteriaCondition query(String where) {
            var selectQuery = org.eclipse.jnosql.communication.query.data.SelectProvider.INSTANCE
                    .apply("FROM Person WHERE " + where, null);
            return new org.eclipse.jnosql.communication.semistructured.SelectQueryParser()
                    .apply(selectQuery, org.eclipse.jnosql.communication.semistructured.CommunicationObserverParser.EMPTY)
                    .query().condition().orElseThrow();
        }

        private void assertEquivalent(CriteriaCondition data, CriteriaCondition query) {
            assertThat(data.condition()).isEqualTo(query.condition());
            assertThat(data.isNative()).isEqualTo(query.isNative());
            if (data.isNative()) {
                assertThat(function(data.leftOperand())).isEqualTo(function(query.leftOperand()));
                assertSameConstant(constant(data.rightOperand()), constant(query.rightOperand()));
            } else {
                assertThat(data.element().name()).isEqualTo(query.element().name());
                assertThat(data.element().get()).isEqualTo(query.element().get());
            }
        }

        private void assertSameConstant(Object data, Object query) {
            if (data instanceof Number left && query instanceof Number right) {
                assertThat(new BigDecimal(left.toString())).isEqualByComparingTo(new BigDecimal(right.toString()));
            } else {
                assertThat(data).isEqualTo(query);
            }
        }

        @Test
        @DisplayName("Native functions")
        void shouldMatchFunctions() {
            assertEquivalent(parse(NAME.upper().equalTo("JAVA")), query("UPPER(name) = 'JAVA'"));
            assertEquivalent(parse(NAME.length().greaterThan(5)), query("LENGTH(name) > 5"));
            assertEquivalent(parse(NAME.left(3).equalTo("Jav")), query("LEFT(name, 3) = 'Jav'"));
            assertEquivalent(parse(PRICE.abs().greaterThanEqual(BigDecimal.valueOf(100))),
                    query("ABS(price) >= 100"));
        }

        @Test
        @DisplayName("Attribute comparison")
        void shouldMatchAttributes() {
            assertEquivalent(parse(STOCK.lessThan(MINIMUM_STOCK)), query("stock < minimumStock"));
        }

        @Test
        @DisplayName("Arithmetic")
        void shouldMatchArithmetic() {
            assertEquivalent(parse(INCOME.minus(EXPENSES).abs().greaterThan(BigDecimal.valueOf(100))),
                    query("ABS(income - expenses) > 100"));
        }
    }

    @Nested
    @DisplayName("When a restriction is reused")
    class WhenLifecycle {

        @Test
        @DisplayName("Each conversion builds a new function tree, so no evaluation state is shared")
        void shouldNotShareState() {
            var restriction = AGE.greaterThan(NumericLiteral.of(10).negated().abs());
            var first = parse(restriction).element().value();
            var second = parse(restriction).element().value();
            assertThat(first).isNotSameAs(second);
            assertThat(first.get()).isEqualTo(second.get());
            assertThat(Value.of(first.get())).isNotNull();
        }
    }
}
