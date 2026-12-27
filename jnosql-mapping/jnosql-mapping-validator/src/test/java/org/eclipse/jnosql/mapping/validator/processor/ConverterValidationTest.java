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
package org.eclipse.jnosql.mapping.validator.processor;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Converter validation (CNV) through the annotation processor")
class ConverterValidationTest {

    private static final String TYPES = """
            record Email(String value) { }
            class EmailConverter implements AttributeConverter<Email, String> {
                public String convertToDatabaseColumn(Email attribute) { return null; }
                public Email convertToEntityAttribute(String dbData) { return null; } }
            abstract class Generic<T, D> implements AttributeConverter<T, D> { }
            class Inherited extends Generic<Email, String> {
                public String convertToDatabaseColumn(Email attribute) { return null; }
                public Email convertToEntityAttribute(String dbData) { return null; } }
            class LongConverter implements AttributeConverter<Long, String> {
                public String convertToDatabaseColumn(Long attribute) { return null; }
                public Long convertToEntityAttribute(String dbData) { return null; } }
            """;

    @Test
    @DisplayName("Should report CNV-002 for an incompatible attribute and accept compatible ones")
    void shouldCheckEntitySideType() throws Exception {
        var outcome = ProcessorCompilation.compile(null, TYPES + """
                @Entity class Product { @Id String id;
                    @Column @Convert(EmailConverter.class) BigDecimal price;
                    @Column @Convert(EmailConverter.class) Email email;
                    @Column @Convert(Inherited.class) Email inherited;
                    @Column @Convert(Inherited.class) BigDecimal wrong;
                    @Column @Convert(LongConverter.class) long primitive;
                    @Column @Convert(LongConverter.class) Long wrapper; }
                """);

        assertThat(outcome.errorsOf("CNV-002")).hasSize(2)
                .anyMatch(message -> message.contains("Converter EmailConverter cannot convert the persistent"
                        + " attribute Product.price of type BigDecimal"))
                .anyMatch(message -> message.contains("Converter Inherited cannot convert"));
        assertThat(outcome.errorsOf("ATR-004")).isEmpty();
    }

    @Test
    @DisplayName("Should defer when the attribute or converter type is unresolved")
    void shouldDeferUnresolved() throws Exception {
        var outcome = ProcessorCompilation.compile(null, TYPES + """
                @Entity class Pending { @Id String id;
                    @Column @Convert(EmailConverter.class) Missing value;
                    @Column @Convert(Unknown.class) Email other; }
                """);

        assertThat(outcome.errorsOf("CNV-002")).isEmpty();
    }

    @Test
    @DisplayName("Should report CNV-001 when a converter does not implement AttributeConverter")
    void shouldReportInvalidContract() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Converter class NotAConverter { }
                @Converter(autoApply = true) class Raw implements AttributeConverter { 
                    public Object convertToDatabaseColumn(Object a) { return null; }
                    public Object convertToEntityAttribute(Object a) { return null; } }
                """);

        assertThat(outcome.errorsOf("CNV-001")).hasSize(2);
    }

    @Test
    @DisplayName("Should report CNV-004 for competing auto-apply converters and accept an explicit override")
    void shouldReportConflictingConverters() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                record Email(String value) { }
                @Converter(autoApply = true) class First implements AttributeConverter<Email, String> {
                    public String convertToDatabaseColumn(Email a) { return null; }
                    public Email convertToEntityAttribute(String a) { return null; } }
                @Converter(autoApply = true) class Second implements AttributeConverter<Email, String> {
                    public String convertToDatabaseColumn(Email a) { return null; }
                    public Email convertToEntityAttribute(String a) { return null; } }
                @Entity class Override { @Id String id; @Column @Convert(First.class) Email email; }
                """);

        assertThat(outcome.errorsOf("CNV-004")).singleElement().asString().contains("Email");
        assertThat(outcome.errorsOf("CNV-002")).isEmpty();
    }

    @Test
    @DisplayName("Should accept a single auto-apply converter and a plain converter")
    void shouldAcceptValidConverters() throws Exception {
        var outcome = ProcessorCompilation.compile(null, TYPES + """
                @Converter(autoApply = true) class Auto implements AttributeConverter<Email, String> {
                    public String convertToDatabaseColumn(Email a) { return null; }
                    public Email convertToEntityAttribute(String a) { return null; } }
                @Converter class Managed implements AttributeConverter<Email, String> {
                    Managed(String dependency) { }
                    public String convertToDatabaseColumn(Email a) { return null; }
                    public Email convertToEntityAttribute(String a) { return null; } }
                """);

        assertThat(outcome.errors()).isEmpty();
    }

    @Test
    @DisplayName("Should report CNV-005 for a converter on an unmapped static member")
    void shouldReportUnsupportedMember() throws Exception {
        var outcome = ProcessorCompilation.compile(null, TYPES + """
                @Entity class Holder { @Id String id; @Convert(EmailConverter.class) static Email shared; }
                """);

        assertThat(outcome.errorsOf("CNV-005")).singleElement().asString().contains("shared");
    }

    @Test
    @DisplayName("Should report CNV-006 for inner-class and enum converters")
    void shouldReportUnusableConverters() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                record Email(String value) { }
                class Outer { @Converter class Inner implements AttributeConverter<Email, String> {
                    public String convertToDatabaseColumn(Email a) { return null; }
                    public Email convertToEntityAttribute(String a) { return null; } } }
                @Converter enum Constants implements AttributeConverter<Email, String> { INSTANCE;
                    public String convertToDatabaseColumn(Email a) { return null; }
                    public Email convertToEntityAttribute(String a) { return null; } }
                """);

        assertThat(outcome.errorsOf("CNV-006")).hasSize(2);
    }

    @Test
    @DisplayName("Should report a shared converter incompatibility once per attribute and honor the modes")
    void shouldDeduplicateAndApplyModes() throws Exception {
        String declaration = TYPES + """
                @Entity class A { @Id String id; @Column @Convert(EmailConverter.class) BigDecimal price; }
                """;

        var error = ProcessorCompilation.compile(null, declaration);
        var warn = ProcessorCompilation.compile("WARN", declaration);
        var off = ProcessorCompilation.compile("OFF", declaration);

        assertThat(error.errorsOf("CNV-002")).hasSize(1);
        assertThat(warn.success()).isTrue();
        assertThat(warn.warnings()).hasSize(1);
        assertThat(off.warnings()).isEmpty();
        assertThat(off.errors()).isEmpty();
    }
}
