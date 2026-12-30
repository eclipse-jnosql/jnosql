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
package org.eclipse.jnosql.mapping.validator.repository;

import org.eclipse.jnosql.mapping.validator.model.AnnotationDeclaration;
import org.eclipse.jnosql.mapping.validator.model.MethodKind;
import org.eclipse.jnosql.mapping.validator.model.RepositoryDeclaration;
import org.eclipse.jnosql.mapping.validator.model.RepositoryMethod;
import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.JNOSQL_PERSON;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.PERSON;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.PERSON_NAME;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.REPOSITORY_NAME;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.crud;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.repository;

@DisplayName("RepositoryOwnershipResolver")
class RepositoryOwnershipResolverTest {

    private static final Map<String, List<AnnotationDeclaration>> JPA_PERSON =
            Map.of(PERSON_NAME, List.of(AnnotationDeclaration.of("jakarta.persistence.Entity")));
    private static final Map<String, List<AnnotationDeclaration>> PLAIN_PERSON = Map.of(PERSON_NAME, List.of());

    private static RepositoryOwnership resolve(String provider, Map<String, List<AnnotationDeclaration>> types) {
        return RepositoryOwnershipResolver.resolve(repository(provider, true, List.of(crud(PERSON)), types));
    }

    @Test
    @DisplayName("Should confirm an explicit Eclipse JNoSQL provider even when the entity cannot be resolved")
    void shouldConfirmExplicitProvider() {
        assertThat(resolve("Eclipse_JNoSQL", Map.of())).isEqualTo(RepositoryOwnership.JNOSQL);
        assertThat(resolve("eclipse_jnosql", JPA_PERSON)).isEqualTo(RepositoryOwnership.JNOSQL);
    }

    @Test
    @DisplayName("Should ignore repositories assigned to another provider")
    void shouldIgnoreForeignProvider() {
        assertThat(resolve("mongodb", JNOSQL_PERSON)).isEqualTo(RepositoryOwnership.FOREIGN);
    }

    @Test
    @DisplayName("Should ignore interfaces that are not annotated as repositories")
    void shouldIgnoreNonRepository() {
        var declaration = new RepositoryDeclaration(REPOSITORY_NAME, "", List.of(crud(PERSON)), List.of(), List.of(), true, JNOSQL_PERSON, List.of(), Map.of());

        assertThat(RepositoryOwnershipResolver.resolve(declaration)).isEqualTo(RepositoryOwnership.FOREIGN);
    }

    @Test
    @DisplayName("Should select Eclipse JNoSQL automatically for a Jakarta NoSQL entity")
    void shouldSelectAutomaticallyForEntity() {
        assertThat(resolve("", JNOSQL_PERSON)).isEqualTo(RepositoryOwnership.JNOSQL);
    }

    @Test
    @DisplayName("Should not own Jakarta Persistence entities, records, projections or other types")
    void shouldNotOwnOtherTypes() {
        assertThat(resolve("", JPA_PERSON)).isEqualTo(RepositoryOwnership.FOREIGN);
        assertThat(resolve("", PLAIN_PERSON)).isEqualTo(RepositoryOwnership.FOREIGN);
    }

    @Test
    @DisplayName("Should leave the ownership undetermined while the entity is unresolved or absent")
    void shouldLeaveUndetermined() {
        assertThat(resolve("", Map.of())).isEqualTo(RepositoryOwnership.UNDETERMINED);
        assertThat(RepositoryOwnershipResolver.resolve(repository("", true, List.of(), Map.of())))
                .isEqualTo(RepositoryOwnership.UNDETERMINED);
    }

    @Test
    @DisplayName("Should find the entity from the first level of the method signatures when the interface is not generic")
    void shouldFindEntityFromMethods() {
        var list = TypeSignature.parameterized(TypeDescriptor.of("java.util.List"), List.of(PERSON));
        var method = new RepositoryMethod("findAll", list, List.of(), List.of(), MethodKind.ABSTRACT, REPOSITORY_NAME);
        var types = Map.of(PERSON_NAME, JNOSQL_PERSON.get(PERSON_NAME), "java.util.List", List.<AnnotationDeclaration>of());

        assertThat(RepositoryOwnershipResolver.resolve(repository("", true, List.of(), types, method))).isEqualTo(RepositoryOwnership.JNOSQL);
        assertThat(RepositoryOwnershipResolver.resolve(repository("", true, List.of(), Map.of("java.util.List", List.of()), method)))
                .isEqualTo(RepositoryOwnership.UNDETERMINED);
        assertThat(RepositoryOwnershipResolver.resolve(repository("", true, List.of(TypeSignature.of(TypeDescriptor.of("x.Marker"))),
                Map.of(PERSON_NAME, List.of()), method))).isEqualTo(RepositoryOwnership.FOREIGN);
    }
}
