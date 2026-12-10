package org.example.analyzer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class OverriddenMethodsCalculatorTest {
    private final OverriddenMethodsCalculator calculator = new OverriddenMethodsCalculator();

    @Test
    void countsDeclaredOverridesAndInterfaceImplementationsOnce() {
        ClassInfo rootInterface = type("api/Root", "java/lang/Object", List.of(),
                Opcodes.ACC_PUBLIC | Opcodes.ACC_INTERFACE,
                method("run", "()Ljava/lang/Object;", Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT),
                method("staticMethod", "()V", Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC));
        ClassInfo childInterface = type("api/Child", "java/lang/Object", List.of("api/Root"),
                Opcodes.ACC_PUBLIC | Opcodes.ACC_INTERFACE);
        ClassInfo secondInterface = type("api/Second", "java/lang/Object", List.of(),
                Opcodes.ACC_PUBLIC | Opcodes.ACC_INTERFACE,
                method("run", "()Ljava/lang/Object;", Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT));
        ClassInfo base = type("base/Base", "java/lang/Object", List.of("api/Child"),
                Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT,
                method("foo", "()V", Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT),
                method("build", "()Ljava/lang/Object;", Opcodes.ACC_PUBLIC),
                method("packageOnly", "()V", 0),
                method("hidden", "()V", Opcodes.ACC_PRIVATE),
                method("utility", "()V", Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC),
                method("compiler", "()V", Opcodes.ACC_PUBLIC | Opcodes.ACC_SYNTHETIC),
                method("bridge", "()V", Opcodes.ACC_PUBLIC | Opcodes.ACC_BRIDGE));
        ClassInfo derived = type("app/Derived", "base/Base", List.of("api/Second"),
                Opcodes.ACC_PUBLIC,
                method("foo", "()V", Opcodes.ACC_PUBLIC),
                method("build", "()Ljava/lang/String;", Opcodes.ACC_PUBLIC),
                method("run", "()Ljava/lang/String;", Opcodes.ACC_PUBLIC),
                method("foo", "(I)V", Opcodes.ACC_PUBLIC),
                method("packageOnly", "()V", Opcodes.ACC_PUBLIC),
                method("hidden", "()V", Opcodes.ACC_PUBLIC),
                method("utility", "()V", Opcodes.ACC_PUBLIC),
                method("staticMethod", "()V", Opcodes.ACC_PUBLIC),
                method("compiler", "()V", Opcodes.ACC_PUBLIC | Opcodes.ACC_SYNTHETIC),
                method("bridge", "()V", Opcodes.ACC_PUBLIC | Opcodes.ACC_BRIDGE),
                method("toString", "()Ljava/lang/String;", Opcodes.ACC_PUBLIC),
                method("<init>", "()V", Opcodes.ACC_PUBLIC),
                method("<clinit>", "()V", Opcodes.ACC_STATIC));
        ClassInfo grandChild = type("app/GrandChild", "app/Derived", List.of(),
                Opcodes.ACC_PUBLIC, method("foo", "()V", Opcodes.ACC_PUBLIC));
        ClassInfo samePackageChild = type("base/SamePackageChild", "base/Base", List.of(),
                Opcodes.ACC_PUBLIC, method("packageOnly", "()V", Opcodes.ACC_PUBLIC));

        Map<String, Integer> counts = calculator.calculate(List.of(derived, rootInterface,
                grandChild, childInterface, base, secondInterface, samePackageChild));

        assertEquals(Map.of("base/Base", 0, "app/Derived", 3,
                "app/GrandChild", 1, "base/SamePackageChild", 1), counts);
        assertFalse(counts.containsKey("api/Root"));
    }

    @Test
    void countsImplementationFromScannedJar() throws IOException {
        var classes = new JarClassScanner().scanWithMethodNode(Path.of("src/main/resources/sample.jar"));

        Map<String, Integer> counts = calculator.calculate(classes);

        assertEquals(1, counts.get("P3"));
        assertEquals(0, counts.get("X"));
        assertFalse(counts.containsKey("Y"));
    }

    @Test
    void countsGenericOverrideThroughCompilerBridge(@TempDir Path tempDir) throws IOException {
        Path jar = tempDir.resolve("generic-overrides.jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            addClass(output, Mapper.class);
            addClass(output, StringMapper.class);
        }

        JarClassScanner scanner = new JarClassScanner();
        List<ClassInfo> classes = scanner.scanWithMethodNode(jar);
        assertEquals(classes, scanner.scanWithVisitor(jar));
        Map<String, Integer> counts = calculator.calculate(classes);

        assertEquals(1, counts.get(StringMapper.class.getName().replace('.', '/')));
    }

    private static void addClass(JarOutputStream output, Class<?> fixture) throws IOException {
        String entryName = fixture.getName().replace('.', '/') + ".class";
        output.putNextEntry(new JarEntry(entryName));
        try (InputStream bytecode = fixture.getResourceAsStream("/" + entryName)) {
            if (bytecode == null) {
                throw new IOException("Missing test class: " + entryName);
            }
            bytecode.transferTo(output);
        }
        output.closeEntry();
    }

    private interface Mapper<T> {
        T map(T value);
    }

    private static final class StringMapper implements Mapper<String> {
        @Override
        public String map(String value) {
            return value;
        }

        public String map(Integer value) {
            return value.toString();
        }
    }

    private static ClassInfo type(String name, String parent, List<String> interfaces,
                                  int access, MethodInfo... methods) {
        return new ClassInfo(name, parent, interfaces, access, 0, List.of(methods),
                new AbcMetrics(0, 0, 0));
    }

    private static MethodInfo method(String name, String descriptor, int access) {
        return new MethodInfo(name, descriptor, access);
    }
}
