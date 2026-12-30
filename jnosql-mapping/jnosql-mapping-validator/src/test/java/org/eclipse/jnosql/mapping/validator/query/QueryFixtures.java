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

import org.eclipse.jnosql.mapping.validator.model.AttributeDeclaration;
import org.eclipse.jnosql.mapping.validator.model.Compatibility;
import org.eclipse.jnosql.mapping.validator.model.ConverterReference;
import org.eclipse.jnosql.mapping.validator.model.Embedding;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import java.util.List;
import java.util.Set;

final class QueryFixtures {

    static final TypeDescriptor LONG = TypeDescriptor.of("java.lang.Long");
    static final TypeDescriptor INTEGER = TypeDescriptor.of("java.lang.Integer");
    static final TypeDescriptor STRING = TypeDescriptor.of("java.lang.String");
    static final TypeDescriptor BOOLEAN = TypeDescriptor.of("java.lang.Boolean");
    static final TypeDescriptor DECIMAL = TypeDescriptor.of("java.math.BigDecimal");
    static final TypeDescriptor DATE = TypeDescriptor.of("java.time.LocalDate");
    static final TypeDescriptor DATE_TIME = TypeDescriptor.of("java.time.LocalDateTime");
    static final TypeDescriptor UUID = TypeDescriptor.of("java.util.UUID");
    static final TypeDescriptor LIST = new TypeDescriptor("java.util.List",
            Set.of("java.util.List", "java.util.Collection", "java.lang.Iterable"));
    static final String PERSON = "com.acme.Person";
    static final String ADDRESS = "com.acme.Address";
    static final String CONTACT = "com.acme.Contact";

    private QueryFixtures() {
    }

    static AttributeDeclaration attribute(String property, String name, TypeDescriptor type) {
        return new AttributeDeclaration(property, name, type, false, "", "", null);
    }

    static AttributeDeclaration identifier(String property, TypeDescriptor type) {
        return new AttributeDeclaration(property, "_id", type, true, "_id", "", null);
    }

    static AttributeDeclaration converted(String property, TypeDescriptor type) {
        ConverterReference converter = new ConverterReference("com.acme.Converter", "Converter", STRING, Compatibility.COMPATIBLE);
        return new AttributeDeclaration(property, property, type, false, "", "", converter);
    }

    static AttributeDeclaration embedded(String property, String name, String type, boolean grouping) {
        return new AttributeDeclaration(property, name, TypeDescriptor.of(type), false, "", "", null, new Embedding(type, grouping));
    }

    static EntityDeclaration entity(String name, boolean record, AttributeDeclaration... attributes) {
        return declaration(name, true, false, record, attributes);
    }

    static EntityDeclaration embeddable(String name, AttributeDeclaration... attributes) {
        return declaration(name, false, true, false, attributes);
    }

    static EntityDeclaration person() {
        return entity(PERSON, false, identifier("code", LONG), attribute("name", "person_name", STRING),
                attribute("age", "age", INTEGER), attribute("birth", "birth", DATE), attribute("active", "active", BOOLEAN),
                attribute("tags", "tags", LIST), converted("nickname", STRING),
                embedded("address", "address", ADDRESS, true), embedded("contact", "contact", CONTACT, false));
    }

    static List<EntityDeclaration> known() {
        return List.of(person(),
                embeddable(ADDRESS, attribute("city", "city", STRING), attribute("street", "road", STRING)),
                embeddable(CONTACT, attribute("email", "mail", STRING)));
    }

    static PersistentAttributes personAttributes() {
        return PersistentAttributes.of(person(), known());
    }

    static TypeSignature signature(TypeDescriptor type) {
        return TypeSignature.of(type);
    }

    static TypeSignature listOf(TypeDescriptor element) {
        return TypeSignature.parameterized(LIST, List.of(signature(element)));
    }

    private static EntityDeclaration declaration(String name, boolean entity, boolean embeddable, boolean record,
                                                 AttributeDeclaration... attributes) {
        return new EntityDeclaration(name, name.substring(name.lastIndexOf('.') + 1), record ? "a record" : "a class", entity, false,
                embeddable, false, false, false, record, List.of(attributes), List.of(), List.of());
    }
}
