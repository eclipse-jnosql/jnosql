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


import jakarta.data.constraint.EqualTo;
import jakarta.data.constraint.GreaterThan;
import jakarta.data.page.Page;
import jakarta.data.page.PageRequest;
import jakarta.data.repository.By;
import jakarta.data.repository.Find;
import jakarta.data.repository.Is;
import jakarta.data.repository.OrderBy;
import jakarta.data.repository.Query;
import jakarta.data.repository.Repository;
import jakarta.data.repository.Save;
import jakarta.data.repository.Select;
import jakarta.data.restrict.Restriction;
import org.eclipse.jnosql.mapping.semistructured.entities.Person;

import java.util.List;
import java.util.Optional;

@Repository
public interface ComicBookBookStore {

    @Save
    ComicBook save(ComicBook comicBook);

    List<ComicBook> findAll();

    List<ComicBook> findByName(String name);

    @Query("FROM ComicBook WHERE year > 2000")
    List<ComicBook> query();

    @Query("FROM ComicBook WHERE year > ?1")
    List<ComicBook> query(int year);

    @Query("FROM ComicBook WHERE year > ?1")
    Page<ComicBook> query(int year, PageRequest request);

    @Select("name")
    @OrderBy("name")
    @OrderBy(value = "year", descending = true)
    List<String> findByNameAndYear(String name, int year);

    Optional<ComicBook> findById(String id);

    Page<ComicBook> findByName(String name, PageRequest pageRequest);

    long countAll();

    long countByName(String name);

    boolean existsByName(String name);

    void deleteByName(String name);


    @Find
    List<ComicBook> findIdSpecial(@By(By.ID) String id);

    @Find
    List<ComicBook> find(@By("name") String name);

    @Find
    List<ComicBook> findYearAfter(@By("year") @Is(GreaterThan.class) int year);

    @Find
    Page<ComicBook> find(@By("name") String name, PageRequest pageRequest);

    @Find
    List<ComicBook> filter(Restriction<ComicBook> filter);

    @Find
    List<ComicBook> find(@By("name") EqualTo<String> name);


    @Find(Person.class)
    List<Person> findPerson(@By("name") String name);
}
