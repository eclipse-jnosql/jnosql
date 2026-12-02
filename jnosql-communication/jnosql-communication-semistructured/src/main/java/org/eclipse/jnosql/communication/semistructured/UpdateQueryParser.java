/*
 *  Copyright (c) 2024 Contributors to the Eclipse Foundation
 *   All rights reserved. This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License 2.0
 * and Apache License v2.0 which accompanies this distribution.
 * The Eclipse Public License is available at https://www.eclipse.org/legal/epl-2.0
 * and the Apache License v2.0 is available at https://www.apache.org/licenses/LICENSE-2.0.
 * You may elect to redistribute this code under either of these licenses.
 *
 */
package org.eclipse.jnosql.communication.semistructured;


import org.eclipse.jnosql.communication.Params;
import org.eclipse.jnosql.communication.QueryException;
import org.eclipse.jnosql.communication.query.UpdateItem;
import org.eclipse.jnosql.communication.query.data.UpdateProvider;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import static java.util.Objects.requireNonNull;

/**
 * The {@link UpdateQueryParser} has the logic to convert from {@link org.eclipse.jnosql.communication.query.UpdateQuery}
 * to {@link UpdateQueryParams}.
 */
public final class UpdateQueryParser implements BiFunction<org.eclipse.jnosql.communication.query.UpdateQuery, CommunicationObserverParser, UpdateQueryParams> {



    Stream<CommunicationEntity> query(String query, DatabaseManager manager, CommunicationObserverParser observer) {
        var updateQuery = getQuery(query, observer);
        return StreamSupport.stream(manager.update(updateQuery).spliterator(), false);
    }


    CommunicationPreparedStatement prepare(String query, DatabaseManager manager,
                                           CommunicationObserverParser observer) {
        return prepare(query, manager, observer, Clock.systemDefaultZone());
    }

    CommunicationPreparedStatement prepare(String query, DatabaseManager manager,
                                           CommunicationObserverParser observer, Clock clock) {

        Params params = Params.newParams();
        var reference = TemporalReference.live(clock);
        var updateQuery = getQuery(query, params, observer, reference);
        return CommunicationPreparedStatement.update(updateQuery, params, query, manager, reference);
    }



    @Override
    public UpdateQueryParams apply(org.eclipse.jnosql.communication.query.UpdateQuery updateQuery,
                                   CommunicationObserverParser communicationObserverParser) {

        requireNonNull(updateQuery, "updateQuery is required");
        requireNonNull(communicationObserverParser, "columnObserverParser is required");
        Params params = Params.newParams();
        var query = getQuery(params, communicationObserverParser, updateQuery, TemporalReference.live());
        return new UpdateQueryParams(query, params);
    }

    private UpdateQuery getQuery(String query, Params params, CommunicationObserverParser observer,
                                 TemporalReference reference) {
        var updateQuery = UpdateProvider.INSTANCE.apply(query);
        return getQuery(params, observer, updateQuery, reference);
    }

    private UpdateQuery getQuery(Params params, CommunicationObserverParser observer,
                                 org.eclipse.jnosql.communication.query.UpdateQuery updateQuery,
                                 TemporalReference reference) {
        var entity = observer.fireEntity(updateQuery.entity());

        List<Element> set = new ArrayList<>();
        for (UpdateItem updateItem : updateQuery.set()) {
            var field = observer.fireSelectField(entity, updateItem.name());
            var value = Values.get(updateItem.value(), params, reference, observer, entity);
            set.add(Element.of(field, value));
        }
        CriteriaCondition condition = updateQuery.where().map(c -> Conditions.getCondition(c, params, observer, entity, reference))
                .orElse(null);

        return new DefaultUpdateQuery(entity, set, condition);
    }

    private UpdateQuery getQuery(String query, CommunicationObserverParser observer) {

        var updateQuery = UpdateProvider.INSTANCE.apply(query);

        var entity = observer.fireEntity(updateQuery.entity());
        Params params = Params.newParams();
        var reference = TemporalReference.pinned(Clock.systemDefaultZone());

        List<Element> set = new ArrayList<>();

        for (UpdateItem updateItem : updateQuery.set()) {
            var field = observer.fireSelectField(entity, updateItem.name());
            var value = Values.get(updateItem.value(), params, reference, observer, entity);
            set.add(Element.of(field, value));
        }

        CriteriaCondition condition = updateQuery.where()
                .map(c -> Conditions.getCondition(c, params, observer, entity, reference)).orElse(null);

        if (params.isNotEmpty()) {
            throw new QueryException("To run a query with a parameter use a PrepareStatement instead.");
        }
        return new DefaultUpdateQuery(entity, set, condition);
    }
}