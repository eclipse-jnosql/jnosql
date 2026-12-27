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

import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.eclipse.jnosql.mapping.validator.query.AttributeResolution.Status.PROPERTY;
import static org.eclipse.jnosql.mapping.validator.query.AttributeResolution.Status.STORAGE_NAME;
import static org.eclipse.jnosql.mapping.validator.query.AttributeResolution.Status.UNKNOWN;
import static org.eclipse.jnosql.mapping.validator.query.AttributeResolution.Status.UNRESOLVED;
import static org.eclipse.jnosql.mapping.validator.query.QueryFixtures.*;

@DisplayName("PersistentAttributes")
class PersistentAttributesTest {

    private final PersistentAttributes attributes = personAttributes();

    @Test
    @DisplayName("should resolve a property by its Java name and keep its storage name apart")
    void shouldResolveProperty() {
        var resolution = attributes.resolve("name");

        assertThat(resolution.status()).isEqualTo(PROPERTY);
        assertThat(resolution.property()).isEqualTo("name");
        assertThat(resolution.storageName()).isEqualTo("person_name");
        assertThat(resolution.type()).isEqualTo(STRING);
        assertThat(resolution.identifier()).isFalse();
    }

    @Test
    @DisplayName("should resolve a storage name as such, which the mapping passes through")
    void shouldResolveStorageName() {
        var resolution = attributes.resolve("person_name");

        assertThat(resolution.status()).isEqualTo(STORAGE_NAME);
        assertThat(resolution.found()).isTrue();
        assertThat(resolution.property()).isEqualTo("name");
        assertThat(resolution.type()).isEqualTo(STRING);
    }

    @Test
    @DisplayName("should report a name that matches nothing when the metadata is complete")
    void shouldReportUnknownName() {
        var resolution = attributes.resolve("surname");

        assertThat(resolution.status()).isEqualTo(UNKNOWN);
        assertThat(resolution.found()).isFalse();
        assertThat(resolution.type()).isNull();
    }

    @Test
    @DisplayName("should resolve id as the effective identifier, whatever its property name")
    void shouldResolveIdAlias() {
        var resolution = attributes.resolve("ID");

        assertThat(resolution.status()).isEqualTo(PROPERTY);
        assertThat(resolution.property()).isEqualTo("code");
        assertThat(resolution.identifier()).isTrue();
        assertThat(attributes.resolve("code").identifier()).isTrue();
    }

    @Test
    @DisplayName("should prefer a property named id over the identifier alias")
    void shouldPreferPropertyNamedId() {
        var entity = entity(PERSON, false, identifier("code", LONG), attribute("id", "legacy", STRING));

        var resolution = PersistentAttributes.of(entity, List.of(entity)).resolve("id");

        assertThat(resolution.property()).isEqualTo("id");
        assertThat(resolution.type()).isEqualTo(STRING);
        assertThat(resolution.identifier()).isFalse();
    }

    @Test
    @DisplayName("should leave id unresolved when the entity has several identifiers, which is reported by the mapping rules")
    void shouldLeaveAmbiguousIdentifierUnresolved() {
        var entity = entity(PERSON, false, identifier("code", LONG), identifier("legacy", LONG));

        assertThat(PersistentAttributes.of(entity, List.of(entity)).resolve("id").status()).isEqualTo(UNRESOLVED);
    }

    @Test
    @DisplayName("should treat an entity without identifier as having no id alias")
    void shouldNotAliasIdWithoutIdentifier() {
        var entity = entity(PERSON, false, attribute("name", "name", STRING));

        assertThat(PersistentAttributes.of(entity, List.of(entity)).resolve("id").status()).isEqualTo(UNKNOWN);
    }

    @Test
    @DisplayName("should resolve the nested path of a grouping embeddable with the storage namespace of the group")
    void shouldResolveGroupingEmbeddable() {
        var resolution = attributes.resolve("address.street");

        assertThat(resolution.status()).isEqualTo(PROPERTY);
        assertThat(resolution.storageName()).isEqualTo("address.road");
        assertThat(resolution.type()).isEqualTo(STRING);
    }

    @Test
    @DisplayName("should resolve the camel-case form of a nested path")
    void shouldResolveCamelCasePath() {
        var resolution = attributes.resolve("addressCity");

        assertThat(resolution.status()).isEqualTo(PROPERTY);
        assertThat(resolution.name()).isEqualTo("addressCity");
        assertThat(resolution.property()).isEqualTo("address.city");
        assertThat(attributes.resolve("addressZip").status()).isEqualTo(UNKNOWN);
    }

    @Test
    @DisplayName("should resolve a flat embeddable under its own storage name")
    void shouldResolveFlatEmbeddable() {
        assertThat(attributes.resolve("contact.email").storageName()).isEqualTo("mail");
        assertThat(attributes.resolve("contact.email").status()).isEqualTo(PROPERTY);
        assertThat(attributes.resolve("mail").status()).isEqualTo(STORAGE_NAME);
        assertThat(attributes.resolve("mail").property()).isEqualTo("contact.email");
    }

    @Test
    @DisplayName("should resolve the inherited attributes and the components of a record entity")
    void shouldResolveRecordAttributes() {
        var entity = entity(PERSON, true, identifier("code", LONG), attribute("name", "name", STRING));

        var resolved = PersistentAttributes.of(entity, List.of(entity));

        assertThat(resolved.resolve("name").status()).isEqualTo(PROPERTY);
        assertThat(resolved.resolve("id").property()).isEqualTo("code");
    }

    @Test
    @DisplayName("should flag a converted attribute")
    void shouldFlagConverted() {
        assertThat(attributes.resolve("nickname").converted()).isTrue();
        assertThat(attributes.resolve("name").converted()).isFalse();
    }

    @Test
    @DisplayName("should leave names unresolved when an embeddable is unknown, without hiding the known ones")
    void shouldLeaveNamesUnresolvedWhenEmbeddableIsUnknown() {
        EntityDeclaration person = person();
        var resolved = PersistentAttributes.of(person, List.of(person));

        assertThat(resolved.resolve("surname").status()).isEqualTo(UNRESOLVED);
        assertThat(resolved.resolve("address.city").status()).isEqualTo(UNRESOLVED);
        assertThat(resolved.resolve("name").status()).isEqualTo(PROPERTY);
    }

    @Test
    @DisplayName("should leave every name unresolved when the entity is unknown")
    void shouldLeaveEverythingUnresolvedWithoutEntity() {
        var resolved = PersistentAttributes.unresolved();

        assertThat(resolved.resolve("name").status()).isEqualTo(UNRESOLVED);
        assertThat(resolved.resolve("id").status()).isEqualTo(UNRESOLVED);
    }

    @Test
    @DisplayName("should require its arguments")
    void shouldRequireArguments() {
        assertThatNullPointerException().isThrownBy(() -> PersistentAttributes.of(null, List.of()));
        assertThatNullPointerException().isThrownBy(() -> attributes.resolve(null));
    }
}
