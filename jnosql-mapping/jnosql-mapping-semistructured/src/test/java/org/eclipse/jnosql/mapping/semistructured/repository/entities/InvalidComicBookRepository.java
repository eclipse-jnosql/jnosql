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

import jakarta.data.page.CursoredPage;
import jakarta.data.repository.By;
import jakarta.data.repository.Find;
import jakarta.data.repository.Repository;
import org.eclipse.jnosql.mapping.NoSQLRepository;

/**
 * Declarations that are invalid on purpose: the runtime tests verify that the unsupported return types fail. The
 * compile-time validation is covered by the validator tests, so this fixture is compiled in isolation.
 */
@Repository
public interface InvalidComicBookRepository extends NoSQLRepository<ComicBook, String> {

    int deleteByYear(int year);

    @Find
    CursoredPage<ComicBook> invalidCursor(@By("name") String name);
}
