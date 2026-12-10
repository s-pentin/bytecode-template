package org.example.analyzer;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DepthCalculatorTest {
    private final DepthCalculator calculator = new DepthCalculator();

    @Test
    void countsOnlyInheritanceInsideJarRegardlessOfClassOrder() {
        List<ClassInfo> classes = List.of(
                info("demo/Leaf", "demo/Middle", Opcodes.ACC_PUBLIC),
                info("demo/Middle", "demo/Root", Opcodes.ACC_PUBLIC),
                info("demo/Root", "outside/Parent", Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT),
                info("demo/Independent", "java/lang/Object", Opcodes.ACC_PUBLIC),
                info("demo/Contract", "java/lang/Object", Opcodes.ACC_PUBLIC | Opcodes.ACC_INTERFACE)
        );

        Map<String, Integer> depths = calculator.calculate(classes);

        assertEquals(Map.of("demo/Root", 0, "demo/Middle", 1,
                "demo/Leaf", 2, "demo/Independent", 0), depths);
        assertFalse(depths.containsKey("demo/Contract"));
    }

    @Test
    void calculatesDepthFromScannedJar() throws IOException {
        var classes = new JarClassScanner().scanWithMethodNode(Path.of("src/main/resources/sample.jar"));

        Map<String, Integer> depths = calculator.calculate(classes);

        assertEquals(0, depths.get("X"));
        assertEquals(1, depths.get("P3"));
        assertFalse(depths.containsKey("Y"));
    }

    @Test
    void rejectsCyclicClassHierarchy() {
        List<ClassInfo> classes = List.of(
                info("demo/A", "demo/B", Opcodes.ACC_PUBLIC),
                info("demo/B", "demo/A", Opcodes.ACC_PUBLIC)
        );

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> calculator.calculate(classes));
        assertTrue(error.getMessage().contains("cycle"));
    }

    private static ClassInfo info(String name, String parent, int access) {
        return new ClassInfo(name, parent, List.of(), access, 0, List.of(),
                new AbcMetrics(0, 0, 0));
    }
}
