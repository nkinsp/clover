package com.github.nkinsp.clover.nativeimage;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.tools.Diagnostic;
import javax.tools.StandardLocation;

/** Generates one native-image resource per mapped type, including nested classes. */
@SupportedAnnotationTypes("*")
public final class CloverProcessor extends AbstractProcessor {
    private static final String ROOT = "com.github.nkinsp.clover.";
    private static final Set<String> MAPPINGS = Set.of(ROOT + "annotation.Table",
            ROOT + "annotation.EntitySelectMapper", ROOT + "annotation.EntityCascadeMapper");
    private final Set<String> written = new HashSet<>();

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
        for (Element root : round.getRootElements()) {
            if (root instanceof TypeElement type) inspect(type);
        }
        return false; // Other processors, including Lombok, still need these annotations.
    }

    private boolean implementsType(TypeElement type, String name) {
        var target = processingEnv.getElementUtils().getTypeElement(ROOT + name);
        var types = processingEnv.getTypeUtils();
        return target != null && types.isSubtype(types.erasure(type.asType()), types.erasure(target.asType()));
    }

    private void inspect(TypeElement type) {
        if (type.getKind().isInterface() && implementsType(type, "code.BaseRepository")) {
            write(type, true);
            for (var parent : type.getInterfaces()) {
                if (parent instanceof DeclaredType declared && declared.getTypeArguments().size() == 2
                        && declared.asElement().toString().equals(ROOT + "code.BaseRepository")
                        && declared.getTypeArguments().get(1) instanceof DeclaredType entity) {
                    registerHierarchy((TypeElement) entity.asElement());
                }
            }
        } else if (type.getKind().isClass() && (type.getAnnotationMirrors().stream()
                .anyMatch(a -> MAPPINGS.contains(a.getAnnotationType().toString()))
                || implementsType(type, "query.EntityQuery") || implementsType(type, "code.type.JsonType")
                || implementsType(type, "convert.Convert") || implementsType(type, "query.SelectColumnMapperRender")
                || implementsType(type, "code.KeyGenerator") || implementsType(type, "cache.CacheKeyGenerator"))) {
            registerHierarchy(type);
        }
        for (Element child : type.getEnclosedElements()) {
            if (child instanceof TypeElement nested) inspect(nested);
        }
    }

    private void registerHierarchy(TypeElement type) {
        while (!type.getQualifiedName().toString().startsWith("java.")) {
            write(type, false);
            if (!(type.getSuperclass() instanceof DeclaredType parent)) break;
            type = (TypeElement) parent.asElement();
        }
    }

    private void write(TypeElement type, boolean proxy) {
        String name = processingEnv.getElementUtils().getBinaryName(type).toString();
        if (!written.add(name)) return;
        String path = "META-INF/native-image/com.github.nkinsp/clover/" + name + "/reachability-metadata.json";
        String extra = proxy ? ",{\"type\":{\"proxy\":[\"" + name + "\"]}}" : "";
        try (var writer = processingEnv.getFiler().createResource(StandardLocation.CLASS_OUTPUT, "", path, type).openWriter()) {
            writer.write("""
                    {"reflection":[{"type":"%s","allDeclaredConstructors":true,
                    "allDeclaredFields":true,"allDeclaredMethods":true,"allPublicMethods":true}%s]}
                    """.formatted(name, extra));
        } catch (IOException ex) {
            processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, ex.toString(), type);
        }
    }
}
