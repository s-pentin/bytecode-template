package org.example.report;

import org.example.analyzer.AbcMetrics;

public record ProjectSummary(int classCount, int maxInheritanceDepth,
                             double averageInheritanceDepth, double averageOverriddenMethods,
                             double averageFieldCount, AbcMetrics abc) {
}
