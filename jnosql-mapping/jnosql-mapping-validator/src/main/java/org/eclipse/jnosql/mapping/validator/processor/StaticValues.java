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

import com.sun.source.tree.BinaryTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.ParenthesizedTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.TreePath;
import com.sun.source.util.Trees;
import org.eclipse.jnosql.mapping.validator.invocation.StaticValue;

import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.DeclaredType;
import java.util.Optional;

/**
 * Reads the arguments the compiler knows statically: string literals, text blocks, compile-time constants and
 * concatenations of them, and entity class literals. Whatever else an argument is, such as a parameter or the result
 * of a method call, is unresolved; application code is never evaluated. Internal implementation; not part of the
 * supported API.
 */
final class StaticValues {

    private final Trees trees;

    StaticValues(Trees trees) {
        this.trees = trees;
    }

    StaticValue<String> text(TreePath expression) {
        return constant(expression).filter(String.class::isInstance).map(String.class::cast)
                .map(StaticValue::of).orElseGet(StaticValue::unresolved);
    }

    StaticValue<TypeElement> entity(TreePath expression) {
        if (expression.getLeaf() instanceof ParenthesizedTree parenthesized) {
            return entity(new TreePath(expression, parenthesized.getExpression()));
        }
        if (expression.getLeaf() instanceof MemberSelectTree select && select.getIdentifier().contentEquals("class")
                && trees.getTypeMirror(new TreePath(expression, select.getExpression())) instanceof DeclaredType declared
                && declared.asElement() instanceof TypeElement element) {
            return StaticValue.of(element);
        }
        return StaticValue.unresolved();
    }

    private Optional<Object> constant(TreePath expression) {
        Tree leaf = expression.getLeaf();
        return switch (leaf.getKind()) {
            case STRING_LITERAL, INT_LITERAL, LONG_LITERAL, FLOAT_LITERAL, DOUBLE_LITERAL, CHAR_LITERAL,
                 BOOLEAN_LITERAL ->
                    Optional.ofNullable(((LiteralTree) leaf).getValue());
            case PARENTHESIZED -> constant(new TreePath(expression, ((ParenthesizedTree) leaf).getExpression()));
            case PLUS -> concatenation(expression, (BinaryTree) leaf);
            case IDENTIFIER, MEMBER_SELECT -> Optional.ofNullable(trees.getElement(expression))
                    .filter(VariableElement.class::isInstance).map(VariableElement.class::cast)
                    .map(VariableElement::getConstantValue);
            default -> Optional.empty();
        };
    }

    private Optional<Object> concatenation(TreePath expression, BinaryTree plus) {
        Optional<Object> left = constant(new TreePath(expression, plus.getLeftOperand()));
        Optional<Object> right = constant(new TreePath(expression, plus.getRightOperand()));
        if (left.isPresent() && right.isPresent() && (left.get() instanceof String || right.get() instanceof String)) {
            return Optional.of(String.valueOf(left.get()) + right.get());
        }
        return Optional.empty();
    }
}
