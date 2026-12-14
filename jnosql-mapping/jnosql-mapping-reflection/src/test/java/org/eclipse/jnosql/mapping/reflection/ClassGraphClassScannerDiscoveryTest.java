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
package org.eclipse.jnosql.mapping.reflection;

import jakarta.data.repository.DataRepository;
import jakarta.data.repository.Repository;
import jakarta.nosql.AttributeConverter;
import jakarta.nosql.Converter;
import jakarta.nosql.Embeddable;
import jakarta.nosql.Entity;
import jakarta.nosql.Projection;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Compares the class identities discovered by the scanner, not only their number.
 * The names are relative to the {@code org.eclipse.jnosql.mapping.reflection} package.
 */
@DisplayName("ClassGraphClassScanner discovered identities")
class ClassGraphClassScannerDiscoveryTest {

    private static final String BASE_PACKAGE = ClassGraphClassScannerDiscoveryTest.class.getPackageName() + ".";

    private static final ClassGraphClassScanner SCANNER = ClassGraphClassScanner.INSTANCE;

    private static Set<String> names(Set<? extends Class<?>> classes) {
        return classes.stream()
                .map(Class::getName)
                .map(name -> name.substring(BASE_PACKAGE.length()))
                .collect(Collectors.toSet());
    }

    @Test
    @DisplayName("Should discover exactly the classes annotated with Entity")
    void shouldDiscoverExactEntities() {
        assertThat(names(SCANNER.entities()))
                .containsExactlyInAnyOrder(
                    "entities.Actor",
                    "entities.Address",
                    "entities.Animal",
                    "entities.AppointmentBook",
                    "entities.Book",
                    "entities.CarResult",
                    "entities.Computer",
                    "entities.Director",
                    "entities.Download",
                    "entities.Magazine",
                    "entities.Movie",
                    "entities.Person",
                    "entities.UDTEntity",
                    "entities.Vendor",
                    "entities.Worker",
                    "entities.ZipCode",
                    "entities.constructor.BookUser",
                    "entities.constructor.Computer",
                    "entities.constructor.Counter",
                    "entities.constructor.Form",
                    "entities.constructor.Game",
                    "entities.constructor.PetOwner",
                    "entities.constructor.Player",
                    "entities.constructor.Smartphone",
                    "entities.constructor.SuperHero",
                    "entities.constructor.Tablet",
                    "entities.converters.Street",
                    "entities.inheritance.EmailNotification",
                    "entities.inheritance.LargeProject",
                    "entities.inheritance.Notification",
                    "entities.inheritance.NotificationReader",
                    "entities.inheritance.Project",
                    "entities.inheritance.ProjectManager",
                    "entities.inheritance.SmallProject",
                    "entities.inheritance.SmsNotification",
                    "entities.inheritance.SocialMediaNotification",
                    "repository.MethodEntityCustomRepository$SomeEntity");
    }

    @Test
    @DisplayName("Should discover exactly the classes annotated with Embeddable")
    void shouldDiscoverExactEmbeddables() {
        assertThat(names(SCANNER.embeddables()))
                .containsExactlyInAnyOrder(
                    "FieldMetadataTest$BarClass",
                    "MappingTypeTest$BarClass",
                    "entities.Contact",
                    "entities.Job",
                    "entities.Program");
    }

    @Test
    @DisplayName("Should discover exactly the supported Jakarta Data repositories, including indirect ones")
    void shouldDiscoverExactRepositories() {
        assertThat(names(SCANNER.repositories()))
                .containsExactlyInAnyOrder(
                    "RepositoryFilterTest$Persons",
                    "entities.AnimalRepository",
                    "entities.MovieRepository",
                    "entities.PersonRepository",
                    "repository.PersonExtendsRepository");
    }

    @Test
    @DisplayName("Should discover exactly the custom repositories")
    void shouldDiscoverExactCustomRepositories() {
        assertThat(names(SCANNER.customRepositories()))
                .containsExactlyInAnyOrder(
                    "entities.Garage",
                    "entities.Library",
                    "repository.MethodEntityCustomRepository");
    }

    @Test
    @DisplayName("Should discover exactly the annotated projection records")
    void shouldDiscoverExactProjections() {
        assertThat(names(SCANNER.projections()))
                .containsExactlyInAnyOrder(
                    "entities.BookSummary",
                    "entities.CarResult",
                    "entities.ComputerView",
                    "entities.PCView");
    }

    @Test
    @DisplayName("Should discover exactly the auto-apply converters")
    void shouldDiscoverExactAutoApplyConverters() {
        assertThat(names(SCANNER.autoApplyConverters()))
                .containsExactlyInAnyOrder(
                    "entities.converters.EmailConverter",
                    "entities.converters.UUIDConverter");
    }

    @Test
    @DisplayName("Should only contain annotated classes in each category")
    void shouldMatchTheCategoryContract() {
        assertThat(SCANNER.entities()).allMatch(c -> c.isAnnotationPresent(Entity.class));
        assertThat(SCANNER.embeddables()).allMatch(c -> c.isAnnotationPresent(Embeddable.class));
        assertThat(SCANNER.projections())
                .allMatch(c -> c.isRecord() && c.isAnnotationPresent(Projection.class));
        assertThat(SCANNER.repositories()).allMatch(c -> c.isInterface()
                && c.isAnnotationPresent(Repository.class)
                && DataRepository.class.isAssignableFrom(c));
        assertThat(SCANNER.customRepositories()).allMatch(c -> c.isInterface()
                && c.isAnnotationPresent(Repository.class)
                && !DataRepository.class.isAssignableFrom(c));
        assertThat(SCANNER.autoApplyConverters()).allMatch(c -> AttributeConverter.class.isAssignableFrom(c)
                && c.getAnnotation(Converter.class).autoApply());
    }

    @Test
    @DisplayName("Should not report unsupported repositories")
    void shouldNotReportUnsupportedRepositories() {
        assertThat(names(SCANNER.repositories()))
                .doesNotContain("RepositoryFilterTest$Server", "RepositoryFilterTest$OtherServer");
    }
}
