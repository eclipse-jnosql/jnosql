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
package org.eclipse.jnosql.mapping.validator.repository;

import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import java.util.List;
import java.util.Set;

/**
 * The shape of a lifecycle or delete operation after generic substitution: its entity operands, its special
 * parameters and its return type. It decides facts only, so one analysis serves {@code @Insert}, {@code @Update},
 * {@code @Save} and {@code @Delete}, and anything unresolved is reported as undetermined instead of invalid.
 */
final class LifecycleSignature {

    static final String LIMIT = "jakarta.data.Limit";
    static final String ORDER = "jakarta.data.Order";
    static final String SORT = "jakarta.data.Sort";
    static final String PAGE_REQUEST = "jakarta.data.page.PageRequest";
    static final String RESTRICTION = "jakarta.data.restrict.Restriction";

    private static final Set<String> SPECIAL_PARAMETERS = Set.of(LIMIT, ORDER, SORT, PAGE_REQUEST, RESTRICTION);
    private static final Set<String> BATCHES = Set.of("java.util.List", "java.util.Set", "java.util.Collection", "java.lang.Iterable",
            "java.util.Queue", "java.util.SortedSet");
    private static final Set<String> WRAPPERS = Set.of("java.util.Optional", "java.util.stream.Stream", "jakarta.data.page.Page",
            "jakarta.data.page.CursoredPage", "java.util.concurrent.CompletionStage", "java.util.concurrent.CompletableFuture",
            "java.util.Map");
    private static final String VOID = "java.lang.Void";
    private static final Set<String> COUNTS = Set.of("java.lang.Integer", "java.lang.Long");

    private final EntityTypes types;
    private final TypeSignature returnType;
    private final List<Operand> operands;
    private final List<TypeSignature> specials;

    LifecycleSignature(List<TypeSignature> parameterTypes, TypeSignature returnType, EntityTypes types) {
        this.types = types;
        this.returnType = returnType;
        this.specials = parameterTypes.stream().filter(LifecycleSignature::isSpecial).toList();
        this.operands = parameterTypes.stream().filter(type -> !isSpecial(type)).map(this::operandOf).toList();
    }

    List<Operand> operands() {
        return operands;
    }

    List<TypeSignature> specials() {
        return specials;
    }

    TypeSignature returnType() {
        return returnType;
    }

    Deletion deletion() {
        if (operands.stream().anyMatch(operand -> operand.kind() == EntityTypes.Kind.ENTITY)) {
            return Deletion.LIFECYCLE;
        }
        boolean undetermined = operands.stream().anyMatch(operand -> operand.kind() == EntityTypes.Kind.UNKNOWN || operand.form() == Form.UNKNOWN);
        return undetermined ? Deletion.UNDETERMINED : Deletion.PARAMETER_BASED;
    }

    boolean returnsVoid() {
        return returnType.primitive() && !returnType.isArray() && VOID.equals(returnType.type().name());
    }

    /**
     * Checks the return type against the single operand: {@code void}, or the same shape and entity as the operand.
     * Asynchronous and other wrapping return types are incompatible.
     *
     * @return the compatibility
     */
    Compatibility matchesOperand() {
        if (returnsVoid()) {
            return Compatibility.COMPATIBLE;
        }
        Operand output = operandOf(returnType);
        if (!returnType.type().isResolved() || output.form() == Form.UNKNOWN) {
            return Compatibility.UNDETERMINED;
        }
        if (output.form() == Form.UNSUPPORTED) {
            return Compatibility.INCOMPATIBLE;
        }
        if (output.kind() == EntityTypes.Kind.UNKNOWN) {
            return Compatibility.UNDETERMINED;
        }
        Operand input = operands.get(0);
        boolean same = input.form() == output.form() && input.element().type().name().equals(output.element().type().name());
        return same ? Compatibility.COMPATIBLE : Compatibility.INCOMPATIBLE;
    }

    /**
     * Checks that the return type of a lifecycle deletion is {@code void}.
     *
     * @return the compatibility
     */
    Compatibility returnsVoidResult() {
        if (returnsVoid()) {
            return Compatibility.COMPATIBLE;
        }
        return returnType.type().isResolved() ? Compatibility.INCOMPATIBLE : Compatibility.UNDETERMINED;
    }

    /**
     * Checks the return type of a parameter-based deletion, which is {@code void}, {@code int} or {@code long}.
     *
     * @return the compatibility
     */
    Compatibility isDeletionResult() {
        if (returnsVoid()) {
            return Compatibility.COMPATIBLE;
        }
        if (!returnType.type().isResolved()) {
            return Compatibility.UNDETERMINED;
        }
        return !returnType.isArray() && COUNTS.contains(returnType.type().name()) ? Compatibility.COMPATIBLE : Compatibility.INCOMPATIBLE;
    }

    static boolean isSpecial(TypeSignature type) {
        return !type.isArray() && SPECIAL_PARAMETERS.contains(type.type().name());
    }

    private Operand operandOf(TypeSignature type) {
        if (type.isArray()) {
            TypeSignature component = new TypeSignature(type.type(), type.arguments(), type.arrayDimensions() - 1, type.primitive());
            return type.arrayDimensions() == 1 ? new Operand(Form.ARRAY, component, kind(component))
                    : new Operand(Form.UNSUPPORTED, type, EntityTypes.Kind.OTHER);
        }
        String name = type.type().name();
        if (BATCHES.contains(name)) {
            return type.arguments().size() == 1 ? new Operand(Form.BATCH, type.arguments().get(0), kind(type.arguments().get(0)))
                    : new Operand(Form.UNKNOWN, type, EntityTypes.Kind.UNKNOWN);
        }
        if (WRAPPERS.contains(name)) {
            return new Operand(Form.UNSUPPORTED, type, wrappedKind(type));
        }
        return new Operand(Form.SINGLE, type, kind(type));
    }

    private EntityTypes.Kind wrappedKind(TypeSignature wrapper) {
        boolean wraps = !wrapper.arguments().isEmpty() && !"java.util.Map".equals(wrapper.type().name());
        return wraps ? operandOf(wrapper.arguments().get(0)).kind() : EntityTypes.Kind.OTHER;
    }

    private EntityTypes.Kind kind(TypeSignature type) {
        EntityTypes.Kind kind = types.kindOf(type);
        boolean platform = type.type().isResolved() && type.type().name().startsWith("java.");
        return kind == EntityTypes.Kind.UNKNOWN && platform ? EntityTypes.Kind.OTHER : kind;
    }

    /** How an operand carries entities. */
    enum Form { SINGLE, ARRAY, BATCH, UNSUPPORTED, UNKNOWN }

    /** Which form of {@code @Delete} a method declares. */
    enum Deletion { LIFECYCLE, PARAMETER_BASED, UNDETERMINED }

    /** Whether a return type is compatible with what the operation requires. */
    enum Compatibility { COMPATIBLE, INCOMPATIBLE, UNDETERMINED }

    /**
     * A parameter that is not a special parameter.
     *
     * @param form    how the parameter carries entities
     * @param element the entity candidate: the parameter type, or the component or element type of an array or batch
     * @param kind    whether the entity candidate is a Jakarta NoSQL entity
     */
    record Operand(Form form, TypeSignature element, EntityTypes.Kind kind) {
    }
}
