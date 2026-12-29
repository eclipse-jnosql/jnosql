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
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.util.ElementFilter;
import javax.tools.Diagnostic;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Reports violations to the compiler. Whether they are errors or warnings is the reporting policy of the
 * {@link ValidationMode}, not a property of the violations or of the rules. A violation is attached to the member it
 * names when the member is declared by the type, and a violation already reported in an earlier round is not
 * reported again.
 */
final class DiagnosticReporter {

    private final Messager messager;
    private final Diagnostic.Kind kind;
    private final Set<String> reported = new HashSet<>();

    DiagnosticReporter(Messager messager, ValidationMode mode) {
        this.messager = Objects.requireNonNull(messager, "messager is required");
        this.kind = mode == ValidationMode.WARN ? Diagnostic.Kind.WARNING : Diagnostic.Kind.ERROR;
    }

    void report(TypeElement type, Collection<ValidationViolation> violations) {
        violations.stream().filter(violation -> reported.add(violation.subject() + "|" + violation.member()
                + "|" + violation.message()))
                .forEach(violation -> messager.printMessage(kind, violation.message(),
                        locate(type, violation.member()).orElse(type)));
    }

    void report(TypeElement type, Collection<ValidationViolation> violations, Map<String, ExecutableElement> members) {
        violations.stream().filter(violation -> reported.add(violation.subject() + "|" + violation.member()
                + "|" + violation.message()))
                .forEach(violation -> messager.printMessage(kind, violation.message(), declaring(type, violation.member(), members)));
    }

    /**
     * Reports the violations of something that is not a declared element, such as an expression. The location
     * identifies the expression, so the same violation at two places is reported twice and at one place only once.
     */
    void report(Collection<ValidationViolation> violations, String location, BiConsumer<Diagnostic.Kind, String> printer) {
        violations.stream().filter(violation -> reported.add(location + "|" + violation.ruleId() + "|" + violation.message()))
                .forEach(violation -> printer.accept(kind, violation.message()));
    }

    private static Element declaring(TypeElement type, String member, Map<String, ExecutableElement> members) {
        return member == null || !members.containsKey(member) ? type : members.get(member);
    }

    private static Optional<Element> locate(TypeElement type, String member) {
        if (member == null) {
            return Optional.empty();
        }
        Optional<Element> declared = locateDeclared(type, member);
        return declared.isPresent() ? declared : inherited(type, member);
    }

    private static Optional<Element> inherited(TypeElement type, String member) {
        Set<String> visited = new HashSet<>();
        Element current = type;
        while (current instanceof TypeElement candidate && visited.add(candidate.getQualifiedName().toString())) {
            Optional<Element> found = locateDeclared(candidate, member);
            if (found.isPresent()) {
                return found;
            }
            current = candidate.getSuperclass() instanceof DeclaredType parent ? parent.asElement() : null;
        }
        return Optional.empty();
    }

    private static Optional<Element> locateDeclared(TypeElement type, String member) {
        Optional<Element> field = ElementFilter.fieldsIn(type.getEnclosedElements()).stream()
                .filter(candidate -> candidate.getSimpleName().contentEquals(member)).map(Element.class::cast)
                .findFirst();
        Optional<Element> constructor = ElementFilter.constructorsIn(type.getEnclosedElements()).stream()
                .filter(candidate -> Signatures.of(candidate).equals(member)).map(Element.class::cast)
                .findFirst();
        return field.or(() -> constructor).or(() -> parameter(type, member));
    }

    private static Optional<Element> parameter(TypeElement type, String name) {
        return ElementFilter.constructorsIn(type.getEnclosedElements()).stream()
                .map(ExecutableElement::getParameters).flatMap(Collection::stream)
                .filter(candidate -> candidate.getSimpleName().contentEquals(name))
                .map(VariableElement.class::cast).map(Element.class::cast).findFirst();
    }
}
