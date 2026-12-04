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

import jakarta.data.spi.expression.literal.NumericLiteral;
import java.math.BigDecimal;
import jakarta.data.Order;
import jakarta.data.Sort;
import jakarta.data.page.CursoredPage;
import jakarta.data.page.Page;
import jakarta.data.page.PageRequest;
import jakarta.data.repository.Find;
import jakarta.data.repository.OrderBy;
import jakarta.data.restrict.Restriction;
import jakarta.inject.Inject;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.stream.Stream;
import org.assertj.core.api.SoftAssertions;
import org.eclipse.jnosql.communication.semistructured.CriteriaCondition;
import org.eclipse.jnosql.communication.semistructured.Element;
import org.eclipse.jnosql.communication.semistructured.SelectQuery;
import org.eclipse.jnosql.mapping.core.Converters;
import org.eclipse.jnosql.mapping.metadata.EntitiesMetadata;
import org.eclipse.jnosql.mapping.reflection.Reflections;
import org.eclipse.jnosql.mapping.reflection.spi.ReflectionEntityMetadataExtension;
import org.eclipse.jnosql.mapping.repository.LifecycleEventHandler;
import org.eclipse.jnosql.mapping.semistructured.EntityConverter;
import org.eclipse.jnosql.mapping.semistructured.MockProducer;
import org.eclipse.jnosql.mapping.semistructured.SemiStructuredTemplate;
import org.eclipse.jnosql.mapping.semistructured.entities.Product;
import org.eclipse.jnosql.mapping.semistructured.entities._Product;
import org.jboss.weld.junit5.auto.AddExtensions;
import org.jboss.weld.junit5.auto.AddPackages;
import org.jboss.weld.junit5.auto.EnableAutoWeld;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import static org.eclipse.jnosql.communication.Condition.AND;
import static org.eclipse.jnosql.communication.Condition.GREATER_THAN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.jnosql.communication.Condition.EQUALS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@EnableAutoWeld
@AddPackages(value = {Converters.class, EntityConverter.class})
@AddPackages(MockProducer.class)
@AddPackages(Reflections.class)
@AddExtensions({ReflectionEntityMetadataExtension.class})
class CustomRepositoryHandlerRestrictionTest {

    @Inject
    private EntitiesMetadata entitiesMetadata;

    private SemiStructuredTemplate template;

    @Inject
    private Converters converters;

    @Inject
    private LifecycleEventHandler lifecycleEventHandler;

    private ProductRepository repository;


    @BeforeEach
    void setUp() {
        template = Mockito.mock(SemiStructuredTemplate.class);
        CustomRepositoryHandler customRepositoryHandlerForPeople = CustomRepositoryHandler.builder()
                .entitiesMetadata(entitiesMetadata)
                .template(template)
                .lifecycleEventHandler(lifecycleEventHandler)
                .customRepositoryType(ProductRepository.class)
                .converters(converters).build();

        repository = (ProductRepository) Proxy.newProxyInstance(ProductRepository.class.getClassLoader(), new Class[]{ProductRepository.class},
                customRepositoryHandlerForPeople);
    }

    @DisplayName("Should restrict")
    @Test
    void shouldRestrict() {

        when(template.select(any(SelectQuery.class)))
                .thenReturn(Stream.of(new Product()));

        var products = repository.restriction(_Product.name.equalTo("Mac"));
        ArgumentCaptor<SelectQuery> captor = ArgumentCaptor.forClass(SelectQuery.class);
        verify(template).select(captor.capture());
        SelectQuery query = captor.getValue();

        SoftAssertions.assertSoftly(softly -> {
            softly.assertThat(query.name()).isEqualTo("Product");
            softly.assertThat(query.condition()).isPresent();
            CriteriaCondition condition = query.condition().orElseThrow();
            softly.assertThat(condition).isInstanceOf(CriteriaCondition.class);
            softly.assertThat(condition.condition()).isEqualTo(EQUALS);
            softly.assertThat(condition.element()).isEqualTo(Element.of(_Product.NAME, "Mac"));
        });
    }

    @DisplayName("Should restrict page")
    @Test
    void shouldRestrictPage() {

        when(template.select(any(SelectQuery.class)))
                .thenReturn(Stream.of(new Product()));

        when(template.count(any(SelectQuery.class))).thenReturn(19L);

        Page<Product> products = repository.restriction(_Product.name.equalTo("Mac"), PageRequest.ofSize(2));
        ArgumentCaptor<SelectQuery> captor = ArgumentCaptor.forClass(SelectQuery.class);
        verify(template).select(captor.capture());
        SelectQuery query = captor.getValue();

        SoftAssertions.assertSoftly(softly -> {
            softly.assertThat(query.name()).isEqualTo("Product");
            softly.assertThat(query.condition()).isPresent();
            CriteriaCondition condition = query.condition().orElseThrow();
            softly.assertThat(condition).isInstanceOf(CriteriaCondition.class);
            softly.assertThat(condition.condition()).isEqualTo(EQUALS);
            softly.assertThat(condition.element()).isEqualTo(Element.of(_Product.NAME, "Mac"));
            softly.assertThat(products.pageRequest()).isEqualTo(PageRequest.ofSize(2));
            softly.assertThat(products.nextPageRequest()).isEqualTo(PageRequest.ofPage(2).size(2));
        });
    }

    @DisplayName("Should restrict sort")
    @Test
    void shouldRestrictSort() {

        when(template.select(any(SelectQuery.class)))
                .thenReturn(Stream.of(new Product()));

        repository.restriction(_Product.name.equalTo("Mac"), _Product.name.asc());
        ArgumentCaptor<SelectQuery> captor = ArgumentCaptor.forClass(SelectQuery.class);
        verify(template).select(captor.capture());
        SelectQuery query = captor.getValue();

        SoftAssertions.assertSoftly(softly -> {
            softly.assertThat(query.name()).isEqualTo("Product");
            softly.assertThat(query.condition()).isPresent();
            CriteriaCondition condition = query.condition().orElseThrow();
            softly.assertThat(condition).isInstanceOf(CriteriaCondition.class);
            softly.assertThat(condition.condition()).isEqualTo(EQUALS);
            softly.assertThat(condition.element()).isEqualTo(Element.of(_Product.NAME, "Mac"));
            softly.assertThat(query.sorts()).hasSize(1);
            softly.assertThat(query.sorts()).contains(Sort.asc(_Product.NAME));
        });
    }

    @DisplayName("Should restrict order")
    @Test
    void shouldRestrictOrder() {

        when(template.select(any(SelectQuery.class)))
                .thenReturn(Stream.of(new Product()));

        repository.restriction(_Product.name.equalTo("Mac"), Order.by(_Product.name.asc(), _Product.price.asc()));
        ArgumentCaptor<SelectQuery> captor = ArgumentCaptor.forClass(SelectQuery.class);
        verify(template).select(captor.capture());
        SelectQuery query = captor.getValue();
        SoftAssertions.assertSoftly(softly -> {
            softly.assertThat(query.name()).isEqualTo("Product");
            softly.assertThat(query.condition()).isPresent();
            CriteriaCondition condition = query.condition().orElseThrow();
            softly.assertThat(condition).isInstanceOf(CriteriaCondition.class);
            softly.assertThat(condition.condition()).isEqualTo(EQUALS);
            softly.assertThat(condition.element()).isEqualTo(Element.of(_Product.NAME, "Mac"));
            softly.assertThat(query.sorts()).hasSize(2);
            softly.assertThat(query.sorts()).contains(Sort.asc(_Product.NAME), Sort.asc(_Product.PRICE));
        });
    }


    @DisplayName("Should restrict sort by annotation")
    @Test
    void shouldRestrictSortByAnnotation() {

        when(template.select(any(SelectQuery.class)))
                .thenReturn(Stream.of(new Product()));

        repository.restrictionOrderByPriceAsc(_Product.name.equalTo("Mac"));
        ArgumentCaptor<SelectQuery> captor = ArgumentCaptor.forClass(SelectQuery.class);
        verify(template).select(captor.capture());
        SelectQuery query = captor.getValue();

        SoftAssertions.assertSoftly(softly -> {
            softly.assertThat(query.name()).isEqualTo("Product");
            softly.assertThat(query.condition()).isPresent();
            CriteriaCondition condition = query.condition().orElseThrow();
            softly.assertThat(condition).isInstanceOf(CriteriaCondition.class);
            softly.assertThat(condition.condition()).isEqualTo(EQUALS);
            softly.assertThat(condition.element()).isEqualTo(Element.of(_Product.NAME, "Mac"));
            softly.assertThat(query.sorts()).hasSize(1);
            softly.assertThat(query.sorts()).contains(Sort.asc(_Product.PRICE));
        });
    }

    @DisplayName("Should have cursor")
    @SuppressWarnings("rawtypes")
    @Test
    void shouldHaveCursor() {

        CursoredPage mock = Mockito.mock(CursoredPage.class);
        when(mock.content()).thenReturn(List.of(new Product()));

        when(template.selectCursor(any(SelectQuery.class), any(PageRequest.class))).thenReturn(mock);

        CursoredPage<Product> cursor = repository.cursor(_Product.name.equalTo("Mac"), PageRequest.ofSize(10));
        ArgumentCaptor<SelectQuery> captor = ArgumentCaptor.forClass(SelectQuery.class);
        verify(template).selectCursor(captor.capture(), Mockito.any(PageRequest.class));
        SelectQuery query = captor.getValue();

        SoftAssertions.assertSoftly(softly -> {
            softly.assertThat(query.name()).isEqualTo("Product");
            softly.assertThat(query.condition()).isPresent();
            softly.assertThat(cursor.content()).isNotEmpty().isNotNull();
            CriteriaCondition condition = query.condition().orElseThrow();
            softly.assertThat(condition).isInstanceOf(CriteriaCondition.class);
            softly.assertThat(condition.condition()).isEqualTo(EQUALS);
            softly.assertThat(condition.element()).isEqualTo(Element.of(_Product.NAME, "Mac"));
            softly.assertThat(query.sorts()).hasSize(1);
            softly.assertThat(query.sorts()).contains(Sort.asc(_Product.PRICE));
        });
    }

    @DisplayName("Should send a native function restriction with sort")
    @Test
    void shouldSendNativeFunctionWithSort() {
        when(template.select(any(SelectQuery.class))).thenReturn(Stream.of(new Product()));

        repository.restriction(_Product.name.upper().equalTo("MAC"), _Product.price.asc());
        ArgumentCaptor<SelectQuery> captor = ArgumentCaptor.forClass(SelectQuery.class);
        verify(template).select(captor.capture());
        SelectQuery query = captor.getValue();

        CriteriaCondition condition = query.condition().orElseThrow();
        SoftAssertions.assertSoftly(softly -> {
            softly.assertThat(condition.isNative()).isTrue();
            softly.assertThat(condition.condition()).isEqualTo(EQUALS);
            softly.assertThat(nativeFunction(condition).name()).isEqualTo("UPPER");
            softly.assertThat(query.sorts()).contains(Sort.asc(_Product.PRICE));
        });
    }

    @DisplayName("Should send a native function restriction with cursor pagination")
    @SuppressWarnings("rawtypes")
    @Test
    void shouldSendNativeFunctionWithCursor() {
        CursoredPage mock = Mockito.mock(CursoredPage.class);
        when(mock.content()).thenReturn(List.of(new Product()));
        when(template.selectCursor(any(SelectQuery.class), any(PageRequest.class))).thenReturn(mock);

        repository.cursor(_Product.name.length().greaterThan(3), PageRequest.ofSize(10));
        ArgumentCaptor<SelectQuery> captor = ArgumentCaptor.forClass(SelectQuery.class);
        verify(template).selectCursor(captor.capture(), any(PageRequest.class));

        CriteriaCondition condition = captor.getValue().condition().orElseThrow();
        assertThat(condition.condition()).isEqualTo(GREATER_THAN);
        assertThat(nativeFunction(condition).name()).isEqualTo("LENGTH");
    }

    @DisplayName("Should send an evaluable function restriction with offset pagination")
    @Test
    void shouldSendEvaluableFunctionWithPage() {
        when(template.select(any(SelectQuery.class))).thenReturn(Stream.of(new Product()));
        when(template.count(any(SelectQuery.class))).thenReturn(1L);

        repository.restriction(_Product.price.greaterThan(NumericLiteral.of(BigDecimal.TEN).negated().abs()),
                PageRequest.ofSize(2));
        ArgumentCaptor<SelectQuery> captor = ArgumentCaptor.forClass(SelectQuery.class);
        verify(template).select(captor.capture());

        CriteriaCondition condition = captor.getValue().condition().orElseThrow();
        SoftAssertions.assertSoftly(softly -> {
            softly.assertThat(condition.isNative()).isFalse();
            softly.assertThat(condition.element().name()).isEqualTo(_Product.PRICE);
            softly.assertThat(condition.element().get()).isEqualTo(BigDecimal.TEN);
        });
    }


    private static org.eclipse.jnosql.communication.function.NativeFunction nativeFunction(CriteriaCondition condition) {
        return ((org.eclipse.jnosql.communication.semistructured.CriteriaOperand.Function) condition.leftOperand())
                .function();
    }

    public interface ProductRepository {
        @Find
        List<Product> restriction(Restriction<Product> restriction);
        @Find
        Page<Product> restriction(Restriction<Product> restriction, PageRequest pageRequest);

        @Find
        List<Product> restriction(Restriction<Product> restriction, Sort<Product> order);
        @Find
        List<Product> restriction(Restriction<Product> restriction, Order<Product> order);

        @OrderBy(_Product.PRICE)
        @Find
        List<Product> restrictionOrderByPriceAsc(Restriction<Product> restriction);

        @OrderBy(_Product.PRICE)
        @Find
        CursoredPage<Product> cursor(Restriction<Product> restriction, PageRequest pageRequest);
    }

    @Nested
    @DisplayName("When the custom repository handler restriction is tested")
    class WhenTheCustomRepositoryHandlerRestrictionIsTested {
    }
}