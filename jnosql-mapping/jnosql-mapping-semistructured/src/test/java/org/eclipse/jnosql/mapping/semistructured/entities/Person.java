/*
 *   Copyright (c) 2023 Contributors to the Eclipse Foundation
 *    All rights reserved. This program and the accompanying materials
 *    are made available under the terms of the Eclipse Public License 2.0
 *    and Apache License v2.0 which accompanies this distribution.
 *    The Eclipse Public License is available at https://www.eclipse.org/legal/epl-2.0
 *    and the Apache License v2.0 is available at https://www.apache.org/licenses/LICENSE-2.0.
 *
 *    You may elect to redistribute this code under either of these licenses.
 *
 *    Contributors:
 *
 *    Otavio Santana
 */
package org.eclipse.jnosql.mapping.semistructured.entities;

import jakarta.nosql.Entity;

import java.util.List;

@Entity
public class Person extends BasePerson {

    Person() {
    }

    Person(long id, String name, int age, List<String> phones, String ignore, String[] mobiles) {
        super(id, name, age, phones, ignore, mobiles);
    }

    public static PersonBuilder builder() {
        return new PersonBuilder();
    }
}
