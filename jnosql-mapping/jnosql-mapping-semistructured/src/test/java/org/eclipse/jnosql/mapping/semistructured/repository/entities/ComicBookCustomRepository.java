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
package org.eclipse.jnosql.mapping.semistructured.repository.entities;

import jakarta.data.repository.By;
import jakarta.data.repository.Find;
import jakarta.data.repository.First;
import jakarta.data.repository.OrderBy;
import jakarta.data.repository.Repository;
import jakarta.data.repository.Select;

import java.util.List;

@Repository
public interface ComicBookCustomRepository {

    List<ComicBook> findByName(String name);

    @Find
    @First(20)
    List<ComicBook> firstByName(@By("name") String name);


    @Find
    @OrderBy(value = "name", descending = true)
    @OrderBy(value = "year")
    List<ComicBook> sortedByName(@By("name") String name);

    @Find(ComicBook.class)
    @Select("name")
    List<String> namesByName(@By("name") String name);
}
