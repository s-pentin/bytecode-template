package org.example.report;

import org.example.analyzer.AbcMetrics;
import org.example.analyzer.ClassInfo;
import org.objectweb.asm.Opcodes;

import java.io.PrintStream;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ConsoleReportPrinter {
    public void print(List<ClassInfo> scannedTypes, ProjectReport report, PrintStream out) {
        Map<String, ClassReport> byName = new HashMap<>();
        for (ClassReport clazz : report.classes()) {
            byName.put(clazz.name(), clazz);
        }

        for (ClassInfo info : scannedTypes) {
            printType(info, byName.get(info.name()), out);
        }
        printSummary(report.summary(), out);
    }

    private void printType(ClassInfo info, ClassReport metrics, PrintStream out) {
        boolean isInterface = (info.access() & Opcodes.ACC_INTERFACE) != 0;
        out.print(isInterface ? "interface " : "class ");
        out.print(displayName(info.name()));
        if (!isInterface && info.superName() != null) {
            out.print(" extends " + displayName(info.superName()));
        }
        if (!info.interfaces().isEmpty()) {
            out.print(isInterface ? " extends " : " implements ");
            out.print(String.join(", ", info.interfaces().stream().map(this::displayName).toList()));
        }
        if (metrics != null) {
            out.printf(Locale.ROOT, " | depth=%d | overrides=%d | fields=%d | ABC=",
                    metrics.inheritanceDepth(), metrics.overriddenMethods(), metrics.fieldCount());
            printAbc(metrics.abc(), out);
        }
        out.println();
    }

    private void printSummary(ProjectSummary summary, PrintStream out) {
        out.println();
        out.printf(Locale.ROOT,
                "Project summary: classes=%d | maxDepth=%d | avgDepth=%.3f | avgOverrides=%.3f | avgFields=%.3f | ABC=",
                summary.classCount(), summary.maxInheritanceDepth(), summary.averageInheritanceDepth(),
                summary.averageOverriddenMethods(), summary.averageFieldCount());
        printAbc(summary.abc(), out);
        out.println();
    }

    private void printAbc(AbcMetrics abc, PrintStream out) {
        out.printf(Locale.ROOT, "(A=%d, B=%d, C=%d, value=%.3f)",
                abc.assignments(), abc.branches(), abc.conditions(), abc.value());
    }

    private String displayName(String internalName) {
        return internalName.replace('/', '.');
    }
}
