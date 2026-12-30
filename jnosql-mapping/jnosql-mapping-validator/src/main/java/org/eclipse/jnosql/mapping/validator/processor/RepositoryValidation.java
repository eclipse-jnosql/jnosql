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
package org.eclipse.jnosql.mapping.validator.processor;

import org.eclipse.jnosql.mapping.validator.engine.RepositoryEngines;

import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;
import java.util.Collection;
import java.util.Comparator;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Validates the repositories a processing round reaches, with the repository engines the startup validation shares.
 * A repository that references a type the compiler cannot resolve yet is read again in the next rounds, and the
 * reporter drops a diagnostic it has already reported. Internal implementation; not part of the supported API.
 */
final class RepositoryValidation {

    private final Elements elements;
    private final RepositoryEngines engines;
    private final RepositoryDeclarationReader reader;
    private final DiagnosticReporter reporter;
    private final Set<String> deferred = new TreeSet<>();

    RepositoryValidation(Elements elements, RepositoryEngines engines, RepositoryDeclarationReader reader, DiagnosticReporter reporter) {
        this.elements = elements;
        this.engines = engines;
        this.reader = reader;
        this.reporter = reporter;
    }

    void validate(Collection<TypeElement> found) {
        Set<TypeElement> repositories = new TreeSet<>(Comparator.comparing(type -> type.getQualifiedName().toString()));
        repositories.addAll(found);
        deferred.stream().map(elements::getTypeElement).filter(Objects::nonNull).forEach(repositories::add);
        repositories.forEach(this::validate);
    }

    private void validate(TypeElement repository) {
        RepositoryDeclarationReader.Read read = reader.read(repository);
        String name = repository.getQualifiedName().toString();
        if (read.unresolved()) {
            deferred.add(name);
        } else {
            deferred.remove(name);
        }
        reporter.report(repository, engines.repository().validate(read.declaration()).violations(), read.methods());
    }
}
