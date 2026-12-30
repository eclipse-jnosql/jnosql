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

import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.eclipse.jnosql.mapping.validator.query.QueryCompatibility.COMPATIBLE;
import static org.eclipse.jnosql.mapping.validator.query.QueryCompatibility.INCOMPATIBLE;
import static org.eclipse.jnosql.mapping.validator.query.QueryCompatibility.UNDETERMINED;
import static org.eclipse.jnosql.mapping.validator.query.QueryFixtures.*;

@DisplayName("Query type semantics")
class QueryTypeSemanticsTest {

    private static final TypeDescriptor MONEY = TypeDescriptor.of("com.acme.Money");
    private static final TypeDescriptor CURRENCY = new TypeDescriptor("com.acme.Currency", Set.of("com.acme.Currency", "com.acme.Money"));
    private static final TypeDescriptor OBJECT = TypeDescriptor.of("java.lang.Object");

    static Stream<Arguments> scalars() {
        return Stream.of(
                Arguments.of(INTEGER, signature(INTEGER), COMPATIBLE),
                Arguments.of(INTEGER, TypeSignature.primitive("int"), COMPATIBLE),
                Arguments.of(INTEGER, TypeSignature.primitive("long"), COMPATIBLE),
                Arguments.of(DECIMAL, signature(INTEGER), COMPATIBLE),
                Arguments.of(STRING, signature(STRING), COMPATIBLE),
                Arguments.of(DATE, signature(DATE), COMPATIBLE),
                Arguments.of(DATE, signature(DATE_TIME), UNDETERMINED),
                Arguments.of(STRING, signature(INTEGER), INCOMPATIBLE),
                Arguments.of(INTEGER, signature(STRING), INCOMPATIBLE),
                Arguments.of(DATE, signature(STRING), INCOMPATIBLE),
                Arguments.of(BOOLEAN, signature(INTEGER), INCOMPATIBLE),
                Arguments.of(UUID, signature(STRING), INCOMPATIBLE),
                Arguments.of(MONEY, signature(CURRENCY), COMPATIBLE),
                Arguments.of(MONEY, signature(TypeDescriptor.of("com.acme.Other")), UNDETERMINED),
                Arguments.of(MONEY, signature(STRING), UNDETERMINED),
                Arguments.of(MONEY, signature(OBJECT), UNDETERMINED),
                Arguments.of(INTEGER, signature(TypeDescriptor.unresolved("T")), UNDETERMINED),
                Arguments.of(TypeDescriptor.unresolved("T"), signature(INTEGER), UNDETERMINED),
                Arguments.of(LIST, signature(STRING), UNDETERMINED),
                Arguments.of(INTEGER, signature(INTEGER).arrayOf(), UNDETERMINED));
    }

    static Stream<Arguments> memberships() {
        return Stream.of(
                Arguments.of(INTEGER, listOf(LONG), COMPATIBLE),
                Arguments.of(STRING, listOf(INTEGER), INCOMPATIBLE),
                Arguments.of(STRING, signature(STRING), INCOMPATIBLE),
                Arguments.of(INTEGER, TypeSignature.primitive("int").arrayOf(), COMPATIBLE),
                Arguments.of(STRING, signature(INTEGER).arrayOf(), INCOMPATIBLE),
                Arguments.of(STRING, signature(LIST), UNDETERMINED),
                Arguments.of(STRING, listOf(TypeDescriptor.unresolved("T")), UNDETERMINED),
                Arguments.of(STRING, signature(TypeDescriptor.unresolved("T")), UNDETERMINED));
    }

    @ParameterizedTest(name = "{0} with {1} is {2}")
    @MethodSource("scalars")
    @DisplayName("should compare a single operand with an attribute")
    void shouldCompareScalar(TypeDescriptor attribute, TypeSignature operand, QueryCompatibility expected) {
        assertThat(TypeCompatibility.scalar(attribute, operand)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} in {1} is {2}")
    @MethodSource("memberships")
    @DisplayName("should compare the elements of a collection operand with an attribute")
    void shouldCompareMembership(TypeDescriptor attribute, TypeSignature operand, QueryCompatibility expected) {
        assertThat(TypeCompatibility.membership(attribute, operand)).isEqualTo(expected);
    }

    @Test
    @DisplayName("should decide which attribute types an operation supports")
    void shouldDecideOperationSupport() {
        assertThat(QueryOperation.ORDERED.supports(INTEGER)).isEqualTo(COMPATIBLE);
        assertThat(QueryOperation.RANGE.supports(DATE)).isEqualTo(COMPATIBLE);
        assertThat(QueryOperation.ORDERED.supports(STRING)).isEqualTo(COMPATIBLE);
        assertThat(QueryOperation.ORDERED.supports(BOOLEAN)).isEqualTo(INCOMPATIBLE);
        assertThat(QueryOperation.ORDERED.supports(MONEY)).isEqualTo(UNDETERMINED);
        assertThat(QueryOperation.TEXT.supports(STRING)).isEqualTo(COMPATIBLE);
        assertThat(QueryOperation.TEXT.supports(INTEGER)).isEqualTo(INCOMPATIBLE);
        assertThat(QueryOperation.TEXT.supports(LIST)).isEqualTo(UNDETERMINED);
        assertThat(QueryOperation.EQUALITY.supports(BOOLEAN)).isEqualTo(COMPATIBLE);
        assertThat(QueryOperation.NULL_CHECK.supports(LIST)).isEqualTo(UNDETERMINED);
    }

    @Test
    @DisplayName("should accept compatible conditions")
    void shouldAcceptCompatibleConditions() {
        var attributes = personAttributes();

        assertThat(QueryTypeChecker.check(attributes.resolve("age"),
                QueryCondition.of("age", QueryOperation.ORDERED, QueryOperand.value(signature(LONG))))).isEmpty();
        assertThat(QueryTypeChecker.check(attributes.resolve("birth"),
                QueryCondition.of("birth", QueryOperation.RANGE, QueryOperand.value(signature(DATE)),
                        QueryOperand.value(signature(DATE))))).isEmpty();
        assertThat(QueryTypeChecker.check(attributes.resolve("age"),
                QueryCondition.of("age", QueryOperation.MEMBERSHIP, QueryOperand.value(listOf(INTEGER))))).isEmpty();
        assertThat(QueryTypeChecker.check(attributes.resolve("name"),
                QueryCondition.of("name", QueryOperation.TEXT, QueryOperand.value(signature(STRING))))).isEmpty();
        assertThat(QueryTypeChecker.check(attributes.resolve("active"),
                QueryCondition.of("active", QueryOperation.NULL_CHECK))).isEmpty();
    }

    @Test
    @DisplayName("should report an operand that does not suit the attribute, naming each range bound")
    void shouldReportIncompatibleOperands() {
        var attributes = personAttributes();

        var problems = QueryTypeChecker.check(attributes.resolve("age"),
                QueryCondition.of("age", QueryOperation.RANGE, QueryOperand.value(signature(STRING)), QueryOperand.value(signature(LONG))));

        assertThat(problems).singleElement().satisfies(problem -> {
            assertThat(problem.description()).isEqualTo("attribute 'age' of type Integer cannot be used in a range comparison "
                    + "with an operand of type String");
            assertThat(problem.recommendation()).isNotBlank();
        });
        assertThat(QueryTypeChecker.check(attributes.resolve("age"),
                QueryCondition.of("age", QueryOperation.MEMBERSHIP, QueryOperand.value(listOf(STRING))))).hasSize(1);
    }

    @Test
    @DisplayName("should report an operation the attribute type does not support")
    void shouldReportUnsupportedOperation() {
        var attributes = personAttributes();

        assertThat(QueryTypeChecker.check(attributes.resolve("active"),
                QueryCondition.of("active", QueryOperation.ORDERED, QueryOperand.value(signature(BOOLEAN)))))
                .singleElement().extracting(QueryTypeChecker.Problem::description)
                .isEqualTo("attribute 'active' of type Boolean does not support the ordered comparison");
        assertThat(QueryTypeChecker.check(attributes.resolve("age"),
                QueryCondition.of("age", QueryOperation.TEXT, QueryOperand.value(signature(STRING))))).hasSize(1);
    }

    @Test
    @DisplayName("should compare an attribute with another attribute")
    void shouldCompareAttributes() {
        var attributes = personAttributes();
        var age = QueryOperand.attribute(attributes.resolve("age"));

        assertThat(QueryTypeChecker.check(attributes.resolve("code"), QueryCondition.of("code", QueryOperation.EQUALITY, age))).isEmpty();
        assertThat(QueryTypeChecker.check(attributes.resolve("name"), QueryCondition.of("name", QueryOperation.EQUALITY, age))).hasSize(1);
        assertThat(age.attribute()).isTrue();
    }

    @Test
    @DisplayName("should defer converted, unknown and unresolved attributes and operands")
    void shouldDeferWhatCannotBeJudged() {
        var attributes = personAttributes();
        var text = QueryOperand.value(signature(STRING));

        assertThat(QueryTypeChecker.check(attributes.resolve("nickname"),
                QueryCondition.of("nickname", QueryOperation.ORDERED, QueryOperand.value(signature(INTEGER))))).isEmpty();
        assertThat(QueryTypeChecker.check(attributes.resolve("age"),
                QueryCondition.of("age", QueryOperation.EQUALITY, QueryOperand.attribute(attributes.resolve("nickname"))))).isEmpty();
        assertThat(QueryTypeChecker.check(attributes.resolve("age"),
                QueryCondition.of("age", QueryOperation.EQUALITY, QueryOperand.attribute(attributes.resolve("missing"))))).isEmpty();
        assertThat(QueryTypeChecker.check(attributes.resolve("missing"), QueryCondition.of("missing", QueryOperation.EQUALITY, text))).isEmpty();
        assertThat(QueryTypeChecker.check(PersistentAttributes.unresolved().resolve("age"),
                QueryCondition.of("age", QueryOperation.EQUALITY, text))).isEmpty();
        assertThat(QueryTypeChecker.check(attributes.resolve("tags"), QueryCondition.of("tags", QueryOperation.EQUALITY, text))).isEmpty();
    }

    @Test
    @DisplayName("should require as many operands as the operation takes")
    void shouldRequireOperandCount() {
        assertThatIllegalArgumentException().isThrownBy(() -> QueryCondition.of("age", QueryOperation.RANGE,
                QueryOperand.value(signature(INTEGER))));
        assertThatIllegalArgumentException().isThrownBy(() -> QueryCondition.of("age", QueryOperation.NULL_CHECK,
                QueryOperand.value(signature(INTEGER))));
    }
}
