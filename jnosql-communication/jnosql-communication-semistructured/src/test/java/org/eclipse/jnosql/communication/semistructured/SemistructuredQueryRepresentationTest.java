/*
 *  Copyright (c) 2026 Contributors to the Eclipse Foundation
 *   All rights reserved. This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License 2.0
 * and Apache License v2.0 which accompanies this distribution.
 * The Eclipse Public License is available at https://www.eclipse.org/legal/epl-2.0
 * and the Apache License v2.0 is available at https://www.apache.org/licenses/LICENSE-2.0.
 * You may elect to redistribute this code under either of these licenses.
 *
 */
package org.eclipse.jnosql.communication.semistructured;

import jakarta.data.Sort;
import org.eclipse.jnosql.communication.Value;
import org.eclipse.jnosql.communication.function.FunctionArgument;
import org.eclipse.jnosql.communication.function.NativeFunction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Readable representation of execution queries")
class SemistructuredQueryRepresentationTest {

    private static SelectQuery select(long limit, long skip, List<String> columns, List<Sort<?>> sorts,
                                      CriteriaCondition condition, boolean count) {
        return new DefaultSelectQuery(limit, skip, "Product", columns, sorts, condition, count);
    }

    @Test
    void shouldFormatPlainSelect() {
        assertThat(select(0, 0, List.of(), List.of(), null, false)).hasToString("FROM Product");
    }

    @Test
    void shouldFormatProjectionConditionAndSorts() {
        var query = select(0, 0, List.of("name", "price"), List.of(Sort.desc("price"), Sort.asc("name")),
                CriteriaCondition.eq("active", true), false);
        assertThat(query).hasToString(
                "SELECT name, price FROM Product WHERE active = TRUE ORDER BY price DESC, name ASC");
    }

    @Test
    void shouldFormatCount() {
        assertThat(select(0, 0, List.of(), List.of(), null, true)).hasToString("SELECT COUNT(THIS) FROM Product");
    }

    @Test
    void shouldFormatPagination() {
        assertThat(select(10, 0, List.of(), List.of(Sort.desc("price")), null, false))
                .hasToString("FROM Product ORDER BY price DESC LIMIT 10");
        assertThat(select(10, 20, List.of(), List.of(Sort.asc("name")), null, false))
                .hasToString("FROM Product ORDER BY name ASC LIMIT 10 OFFSET 20");
        assertThat(select(0, 20, List.of(), List.of(), null, false)).hasToString("FROM Product OFFSET 20");
    }

    @Test
    void shouldFormatAttributeComparisonAndNestedCondition() {
        var condition = CriteriaCondition.eq("a", 1).and(CriteriaCondition.eq("b", 2).or(CriteriaCondition.eq("c", 3)));
        assertThat(select(0, 0, List.of(), List.of(), condition, false))
                .hasToString("FROM Product WHERE a = 1 AND (b = 2 OR c = 3)");
    }

    @Test
    void shouldFormatDelete() {
        assertThat(new DefaultDeleteQuery("Product", null, List.of())).hasToString("DELETE FROM Product");
        assertThat(new DefaultDeleteQuery("Product", CriteriaCondition.eq("active", false), List.of()))
                .hasToString("DELETE FROM Product WHERE active = FALSE");
        assertThat(new DefaultDeleteQuery("Product", null, List.of("a", "b")))
                .hasToString("DELETE [COLUMNS a, b] FROM Product");
    }

    @Test
    void shouldFormatUpdateWithNullAndLiteral() {
        var query = new DefaultUpdateQuery("Product",
                List.of(Element.of("active", false), Element.of("description", null)),
                CriteriaCondition.eq("id", 1));
        assertThat(query).hasToString("UPDATE Product SET active = FALSE, description = NULL WHERE id = 1");
    }

    @Test
    void shouldFormatFunctionAssignmentWithoutEvaluating() {
        NativeFunction upper = NativeFunction.of("UPPER", FunctionArgument.attribute("name"));
        var query = new DefaultUpdateQuery("Product", List.of(Element.of("name", Value.of(upper))), null);
        assertThat(query).hasToString("UPDATE Product SET name = UPPER(name)");
    }

    @Test
    void shouldKeepEqualityAndHashCode() {
        var one = new DefaultDeleteQuery("Product", null, List.of());
        var two = new DefaultDeleteQuery("Product", null, List.of());
        assertThat(one).isEqualTo(two).hasSameHashCodeAs(two);
    }
}
