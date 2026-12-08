package org.example.report;

import org.example.analyzer.AbcMetrics;
import org.example.analyzer.ClassInfo;
import org.example.analyzer.MethodInfo;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProjectReportBuilderTest {
    private final ProjectReportBuilder builder = new ProjectReportBuilder();

    @Test
    void includesInterfaceAbcAndAveragesOnlyClasses() {
        ClassInfo contract = type("pkg/Contract", "java/lang/Object", List.of(),
                Opcodes.ACC_PUBLIC | Opcodes.ACC_INTERFACE, 9, new AbcMetrics(2, 0, 1));
        ClassInfo root = type("pkg/Root", "outside/Parent", List.of(), Opcodes.ACC_PUBLIC,
                2, new AbcMetrics(1, 2, 2), new MethodInfo("foo", "()V", Opcodes.ACC_PUBLIC));
        ClassInfo child = type("pkg/Child", "pkg/Root", List.of("pkg/Contract"), Opcodes.ACC_PUBLIC,
                1, new AbcMetrics(3, 4, 0), new MethodInfo("foo", "()V", Opcodes.ACC_PUBLIC));
        ClassInfo grandChild = type("pkg/GrandChild", "pkg/Child", List.of(), Opcodes.ACC_PUBLIC,
                0, new AbcMetrics(0, 1, 0), new MethodInfo("foo", "(I)V", Opcodes.ACC_PUBLIC));

        ProjectReport report = builder.build(Path.of("tiny.jar"),
                List.of(child, contract, grandChild, root));

        assertEquals("tiny.jar", report.jar());
        assertEquals(3, report.summary().classCount());
        assertEquals(2, report.summary().maxInheritanceDepth());
        assertEquals(1.0, report.summary().averageInheritanceDepth(), 1e-12);
        assertEquals(1.0 / 3, report.summary().averageOverriddenMethods(), 1e-12);
        assertEquals(1.0, report.summary().averageFieldCount(), 1e-12);
        assertEquals(new AbcMetrics(6, 7, 3), report.summary().abc());
        assertEquals(Math.sqrt(94.0), report.summary().abc().value(), 1e-12);
        assertEquals(List.of("pkg/Child", "pkg/GrandChild", "pkg/Root"),
                report.classes().stream().map(ClassReport::name).toList());
        ClassReport childMetrics = report.classes().get(0);
        assertEquals(1, childMetrics.inheritanceDepth());
        assertEquals(1, childMetrics.overriddenMethods());
        assertEquals(1, childMetrics.fieldCount());
        assertEquals(new AbcMetrics(3, 4, 0), childMetrics.abc());
    }

    @Test
    void keepsInterfaceAbcWhenJarHasNoClasses() {
        ClassInfo contract = type("pkg/Contract", "java/lang/Object", List.of(),
                Opcodes.ACC_PUBLIC | Opcodes.ACC_INTERFACE, 0, new AbcMetrics(1, 1, 1));

        ProjectReport report = builder.build(Path.of("interfaces.jar"), List.of(contract));

        assertEquals(List.of(), report.classes());
        assertEquals(0, report.summary().classCount());
        assertEquals(0, report.summary().maxInheritanceDepth());
        assertEquals(0.0, report.summary().averageInheritanceDepth());
        assertEquals(0.0, report.summary().averageOverriddenMethods());
        assertEquals(0.0, report.summary().averageFieldCount());
        assertEquals(new AbcMetrics(1, 1, 1), report.summary().abc());
    }

    private static ClassInfo type(String name, String parent, List<String> interfaces,
                                  int access, int fields, AbcMetrics abc, MethodInfo... methods) {
        return new ClassInfo(name, parent, interfaces, access, fields, List.of(methods), abc);
    }
}
