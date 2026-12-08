package org.example.report;

import org.example.analyzer.AbcMetrics;

import java.util.List;

public record ClassReport(String name, String superName, List<String> interfaces,
                          int inheritanceDepth, int overriddenMethods, int fieldCount,
                          AbcMetrics abc) {

    public ClassReport {
        interfaces = List.copyOf(interfaces);
    }
}
