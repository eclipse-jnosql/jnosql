/*
 *  Copyright (c) 2024 Contributors to the Eclipse Foundation
 *  All rights reserved. This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License 2.0
 *  and Apache License v2.0 which accompanies this distribution.
 *  The Eclipse Public License is available at https://www.eclipse.org/legal/epl-2.0
 *  and the Apache License v2.0 is available at https://www.apache.org/licenses/LICENSE-2.0.
 *  You may elect to redistribute this code under either of these licenses.
 *  Contributors:
 *  Otavio Santana
 */
package org.eclipse.jnosql.communication.query.data;

import org.eclipse.jnosql.communication.query.EnumQueryValue;
import org.eclipse.jnosql.communication.query.QueryValue;
import org.eclipse.jnosql.query.grammar.data.JDQLParser;

import java.util.function.Function;

enum InItemFunction implements Function<JDQLParser.In_itemContext, QueryValue<?>> {

    INSTANCE;


    @Override
    public QueryValue<?> apply(JDQLParser.In_itemContext item) {
        if(item.literal() != null) {
            return PrimaryFunction.literal(item.literal());
        } else if(item.enum_literal() != null){
            Enum<?> value = EnumConverter.INSTANCE.apply(item.enum_literal().getText());
            return EnumQueryValue.of(value);
        } else if(item.input_parameter() != null){
            return DefaultQueryValue.of(item.input_parameter().getText());
        }
        throw new UnsupportedOperationException("The in item is not supported yet: " + item.getText());
    }
}
