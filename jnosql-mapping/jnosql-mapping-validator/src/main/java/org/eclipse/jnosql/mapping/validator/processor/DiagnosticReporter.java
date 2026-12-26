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

import org.eclipse.jnosql.mapping.validator.config.ValidationMode;
import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;

import javax.annotation.processing.Messager;
import javax.lang.model.element.Element;
import javax.tools.Diagnostic;
import java.util.Collection;
import java.util.Objects;

/**
 * Reports violations to the compiler. Whether they are errors or warnings is the reporting policy of the
 * {@link ValidationMode}, not a property of the violations or of the rules.
 */
final class DiagnosticReporter {

    private final Messager messager;
    private final Diagnostic.Kind kind;

    DiagnosticReporter(Messager messager, ValidationMode mode) {
        this.messager = Objects.requireNonNull(messager, "messager is required");
        this.kind = mode == ValidationMode.WARN ? Diagnostic.Kind.WARNING : Diagnostic.Kind.ERROR;
    }

    void report(Element element, Collection<ValidationViolation> violations) {
        violations.forEach(violation -> messager.printMessage(kind, violation.message(), element));
    }
}
