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
package org.eclipse.jnosql.mapping.validator.runtime;

import jakarta.nosql.AttributeConverter;
import jakarta.nosql.Column;
import jakarta.nosql.Convert;
import jakarta.nosql.DiscriminatorValue;
import jakarta.nosql.Embeddable;
import jakarta.nosql.Entity;
import jakarta.nosql.Id;
import jakarta.nosql.Inheritance;
import jakarta.nosql.MappedSuperclass;
import org.eclipse.jnosql.mapping.validator.config.ValidationMode;
import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Runtime mapping validation")
class RuntimeMappingValidatorTest {

    private final RuntimeMappingValidator validator = RuntimeMappingValidator.of(ValidationMode.ERROR);

    @Test
    @DisplayName("Should accept valid mappings: records, embeddables, converters and inheritance")
    void shouldAcceptValidMappings() {
        List<ValidationViolation> violations = validator.validate(List.of(ValidCustomer.class, ValidRecord.class,
                ValidAddress.class, ValidBase.class, ValidCard.class, ValidCash.class));

        assertThat(violations).isEmpty();
    }

    @Test
    @DisplayName("Should report the same rules as the annotation processor")
    void shouldReportInvalidMappings() {
        List<ValidationViolation> violations = validator.validate(List.of(TwoIds.class, BothRoles.class, BadBinding.class,
                IdentifiedEmbeddable.class, WrongConverter.class, DuplicateOne.class, DuplicateTwo.class));

        assertThat(violations).extracting(ValidationViolation::ruleId)
                .contains("ID-002", "ENT-002", "CTR-004", "EMB-003", "CNV-002", "INH-002");
        assertThat(violations).isSorted().doesNotHaveDuplicates();
        assertThat(violations).allSatisfy(violation -> assertThat(violation.message()).startsWith("[JNoSQL "));
    }

    @Test
    @DisplayName("Should read nothing and report nothing when validation is OFF")
    void shouldSkipWhenOff() {
        assertThat(RuntimeMappingValidator.of(ValidationMode.OFF).validate(List.of(TwoIds.class, BothRoles.class)))
                .isEmpty();
    }

    @Entity
    static class ValidCustomer {
        @Id
        private String id;
        @Column
        private ValidAddress address;
        @Column
        @Convert(IntegerConverter.class)
        private int quantity;
        @Column
        private List<String> tags;
    }

    @Entity
    record ValidRecord(@Id String id, @Column("full_name") String name) {
    }

    @Embeddable
    static class ValidAddress {
        @Column
        private String city;
    }

    @Entity
    @Inheritance
    abstract static class ValidBase {
        @Id
        private String id;
    }

    @Entity
    @DiscriminatorValue("card")
    static class ValidCard extends ValidBase {
        @Column
        private String number;
    }

    @Entity
    @DiscriminatorValue("cash")
    static class ValidCash extends ValidBase {
        @Column
        private String currency;
    }

    @Entity
    static class TwoIds {
        @Id
        private String id;
        @Id("legacy")
        private String legacyId;
    }

    @Entity
    @MappedSuperclass
    static class BothRoles {
        @Id
        private String id;
    }

    @Entity
    static class BadBinding {
        @Id
        private final String id;
        @Column
        private final String name;

        BadBinding(@Id String id, @Column("other") String name) {
            this.id = id;
            this.name = name;
        }
    }

    @Embeddable
    static class IdentifiedEmbeddable {
        @Id
        private String id;
    }

    @Entity
    static class WrongConverter {
        @Id
        private String id;
        @Column
        @Convert(IntegerConverter.class)
        private String text;
    }

    @Entity
    @Inheritance
    abstract static class DuplicateBase {
        @Id
        private String id;
    }

    @Entity
    @DiscriminatorValue("same")
    static class DuplicateOne extends DuplicateBase {
    }

    @Entity
    @DiscriminatorValue("same")
    static class DuplicateTwo extends DuplicateBase {
    }

    public static class IntegerConverter implements AttributeConverter<Integer, String> {
        @Override
        public String convertToDatabaseColumn(Integer attribute) {
            return String.valueOf(attribute);
        }

        @Override
        public Integer convertToEntityAttribute(String dbData) {
            return Integer.valueOf(dbData);
        }
    }
}
