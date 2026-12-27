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

import org.eclipse.jnosql.mapping.validator.model.AnnotationDeclaration;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.eclipse.jnosql.mapping.validator.model.InterfaceDeclaration;
import org.eclipse.jnosql.mapping.validator.model.MethodKind;
import org.eclipse.jnosql.mapping.validator.model.RepositoryDeclaration;
import org.eclipse.jnosql.mapping.validator.model.RepositoryMethod;
import org.eclipse.jnosql.mapping.validator.model.RepositoryParameter;
import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.TypeParameterElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;
import javax.lang.model.util.Elements;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.TreeMap;

/**
 * Adapts a repository known to the compiler to the {@link RepositoryDeclaration} the repository rules validate. It
 * extracts the same facts the runtime reader extracts from a loaded class, so both report the same diagnostics for the
 * same declaration. Inherited methods and the generic interfaces come from compiler metadata, so repositories and
 * entities compiled in another module are read like the ones being compiled. A type the compiler cannot resolve yet is
 * described as unresolved, so the rules defer, and the result states it so the processor reads the repository again in a
 * later round. Internal implementation; not part of the supported API.
 */
final class RepositoryDeclarationReader {

    private static final Set<String> BUILT_IN_INTERFACES = Set.of(
            "jakarta.data.repository.CrudRepository",
            "jakarta.data.repository.BasicRepository",
            "jakarta.data.repository.DataRepository",
            "org.eclipse.jnosql.mapping.NoSQLRepository");
    private static final List<String> LIBRARY_PREFIXES = List.of("java.", "javax.", "jakarta.");
    private static final String OBJECT = "java.lang.Object";

    private final Elements elements;
    private final TypeDescriptors descriptors;
    private final DeclaredAnnotations annotations;
    private final EntityDeclarationReader entities;

    RepositoryDeclarationReader(Elements elements, TypeDescriptors descriptors, DeclaredAnnotations annotations,
                                EntityDeclarationReader entities) {
        this.elements = elements;
        this.descriptors = descriptors;
        this.annotations = annotations;
        this.entities = entities;
    }

    /**
     * A repository read from the compiler.
     *
     * @param declaration the declaration the rules validate
     * @param methods     the method elements by signature, to attach a diagnostic to its method
     * @param unresolved  whether a referenced type could not be resolved yet
     */
    record Read(RepositoryDeclaration declaration, Map<String, ExecutableElement> methods, boolean unresolved) {
    }

    Read read(TypeElement repository) {
        List<AnnotationDeclaration> declared = annotations.of(repository);
        Map<String, ExecutableElement> located = new TreeMap<>();
        List<RepositoryMethod> methods = new ArrayList<>();
        Set<TypeMirror> referenced = new LinkedHashSet<>();
        repository.getInterfaces().forEach(referenced::add);
        for (ExecutableElement method : methods(repository)) {
            RepositoryMethod read = method(method);
            methods.add(read);
            located.putIfAbsent(read.signature(), method);
            referenced.add(method.getReturnType());
            method.getParameters().forEach(parameter -> referenced.add(parameter.asType()));
            findTarget(method).ifPresent(referenced::add);
        }
        Map<String, List<AnnotationDeclaration>> types = new TreeMap<>();
        Map<String, EntityDeclaration> declarations = new TreeMap<>();
        AtomicBoolean unresolved = new AtomicBoolean();
        classes(referenced, unresolved).forEach(type -> {
            types.putIfAbsent(type.getQualifiedName().toString(), annotations.of(type));
            read(type, declarations);
        });
        RepositoryDeclaration declaration = new RepositoryDeclaration(repository.getQualifiedName().toString(), provider(declared),
                repository.getInterfaces().stream().map(this::signature).toList(), declared, methods,
                repository.getKind() == ElementKind.INTERFACE, types, hierarchy(repository), declarations);
        return new Read(declaration, located, unresolved.get());
    }

    private static java.util.Optional<TypeMirror> findTarget(ExecutableElement method) {
        return method.getAnnotationMirrors().stream()
                .filter(mirror -> "jakarta.data.repository.Find".equals(mirror.getAnnotationType().toString()))
                .flatMap(mirror -> mirror.getElementValues().entrySet().stream())
                .filter(entry -> "value".equals(entry.getKey().getSimpleName().toString()))
                .map(entry -> entry.getValue().getValue())
                .filter(TypeMirror.class::isInstance)
                .map(TypeMirror.class::cast)
                .findFirst();
    }

    private static String provider(List<AnnotationDeclaration> declared) {
        return AnnotationDeclaration.find(declared, "jakarta.data.repository.Repository")
                .flatMap(repository -> repository.value("provider")).orElse("");
    }

    private List<ExecutableElement> methods(TypeElement repository) {
        List<ExecutableElement> all = ElementFilter.methodsIn(elements.getAllMembers(repository)).stream()
                .filter(method -> !OBJECT.equals(((TypeElement) method.getEnclosingElement()).getQualifiedName().toString()))
                .toList();
        return all.stream()
                .filter(method -> all.stream().noneMatch(other -> other != method && elements.overrides(other, method, repository)))
                .sorted(Comparator.comparing((ExecutableElement method) -> ((TypeElement) method.getEnclosingElement()).getQualifiedName().toString())
                        .thenComparing(method -> method.getSimpleName().toString()))
                .toList();
    }

    private RepositoryMethod method(ExecutableElement method) {
        List<RepositoryParameter> parameters = method.getParameters().stream()
                .map(parameter -> new RepositoryParameter(parameter.getSimpleName().toString(), signature(parameter.asType()),
                        annotations.of(parameter)))
                .toList();
        return new RepositoryMethod(method.getSimpleName().toString(), signature(method.getReturnType()), parameters,
                annotations.of(method), kind(method), ((TypeElement) method.getEnclosingElement()).getQualifiedName().toString());
    }

    private static MethodKind kind(ExecutableElement method) {
        if (method.getModifiers().contains(Modifier.STATIC)) {
            return MethodKind.STATIC;
        }
        if (method.getModifiers().contains(Modifier.PRIVATE)) {
            return MethodKind.PRIVATE;
        }
        return method.isDefault() ? MethodKind.DEFAULT : MethodKind.ABSTRACT;
    }

    private List<InterfaceDeclaration> hierarchy(TypeElement repository) {
        Map<String, InterfaceDeclaration> found = new TreeMap<>();
        collect(repository, found);
        return List.copyOf(found.values());
    }

    private void collect(TypeElement type, Map<String, InterfaceDeclaration> found) {
        for (TypeMirror parent : type.getInterfaces()) {
            if (parent instanceof DeclaredType declared && declared.asElement() instanceof TypeElement element) {
                String name = element.getQualifiedName().toString();
                if (!BUILT_IN_INTERFACES.contains(name) && !found.containsKey(name)) {
                    found.put(name, declaration(name, element));
                    collect(element, found);
                }
            }
        }
    }

    private InterfaceDeclaration declaration(String name, TypeElement element) {
        return new InterfaceDeclaration(name, element.getTypeParameters().stream()
                .map(TypeParameterElement::getSimpleName).map(Object::toString).toList(),
                element.getInterfaces().stream().map(this::signature).toList());
    }

    private void read(TypeElement type, Map<String, EntityDeclaration> declarations) {
        String name = type.getQualifiedName().toString();
        ElementKind kind = type.getKind();
        if (isLibrary(name) || kind == ElementKind.INTERFACE || kind == ElementKind.ANNOTATION_TYPE || kind == ElementKind.ENUM
                || declarations.containsKey(name)) {
            return;
        }
        declarations.put(name, entities.read(type));
        entities.embeddedTypes(type).forEach(embeddable -> read(embeddable, declarations));
    }

    private static boolean isLibrary(String name) {
        return LIBRARY_PREFIXES.stream().anyMatch(name::startsWith);
    }

    private Set<TypeElement> classes(Set<TypeMirror> mirrors, AtomicBoolean unresolved) {
        Set<TypeElement> classes = new LinkedHashSet<>();
        mirrors.forEach(mirror -> classes(mirror, classes, unresolved));
        return classes;
    }

    private void classes(TypeMirror mirror, Set<TypeElement> classes, AtomicBoolean unresolved) {
        if (mirror.getKind() == TypeKind.ERROR) {
            unresolved.set(true);
        } else if (mirror instanceof ArrayType array) {
            classes(array.getComponentType(), classes, unresolved);
        } else if (mirror instanceof DeclaredType declared) {
            if (declared.asElement() instanceof TypeElement type) {
                classes.add(type);
            }
            declared.getTypeArguments().forEach(argument -> classes(argument, classes, unresolved));
        }
    }

    TypeSignature signature(TypeMirror mirror) {
        if (mirror.getKind() == TypeKind.VOID || mirror.getKind().isPrimitive()) {
            return TypeSignature.primitive(mirror.getKind().name().toLowerCase(java.util.Locale.ROOT));
        }
        if (mirror instanceof ArrayType array) {
            TypeSignature component = signature(array.getComponentType());
            return new TypeSignature(component.type(), component.arguments(), component.arrayDimensions() + 1, component.primitive());
        }
        if (mirror instanceof DeclaredType declared && mirror.getKind() == TypeKind.DECLARED) {
            TypeDescriptor type = descriptors.describe(mirror);
            return declared.getTypeArguments().isEmpty() ? TypeSignature.of(type)
                    : TypeSignature.parameterized(type, declared.getTypeArguments().stream().map(this::signature).toList());
        }
        return TypeSignature.of(TypeDescriptor.unresolved(mirror.toString()));
    }
}
