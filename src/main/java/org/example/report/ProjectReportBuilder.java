package org.example.report;

import org.example.analyzer.AbcMetrics;
import org.example.analyzer.ClassInfo;
import org.example.analyzer.DepthCalculator;
import org.example.analyzer.OverriddenMethodsCalculator;
import org.objectweb.asm.Opcodes;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public final class ProjectReportBuilder {

    public ProjectReport build(Path jarPath, List<ClassInfo> allTypes) {

        Map<String, Integer> depths = new DepthCalculator().calculate(allTypes);
        Map<String, Integer> overrides = new OverriddenMethodsCalculator().calculate(allTypes);
        List<ClassReport> classes = new ArrayList<>();

        long depthTotal = 0;
        long overridesTotal = 0;
        long fieldsTotal = 0;
        long assignments = 0;
        long branches = 0;
        long conditions = 0;
        int maxDepth = 0;

        for (ClassInfo info : allTypes) {
            assignments += info.abc().assignments();
            branches += info.abc().branches();
            conditions += info.abc().conditions();

            if ((info.access() & Opcodes.ACC_INTERFACE) != 0) {
                continue;
            }
            int depth = depths.get(info.name());
            int overriddenMethods = overrides.get(info.name());
            classes.add(new ClassReport(info.name(), info.superName(), info.interfaces(),
                    depth, overriddenMethods, info.fieldCount(), info.abc())
            );
            maxDepth = Math.max(maxDepth, depth);
            depthTotal += depth;
            overridesTotal += overriddenMethods;
            fieldsTotal += info.fieldCount();
        }

        classes.sort(Comparator.comparing(ClassReport::name));
        int count = classes.size();

        ProjectSummary summary = new ProjectSummary(count, maxDepth,
                count == 0 ? 0.0 : (double) depthTotal / count,
                count == 0 ? 0.0 : (double) overridesTotal / count,
                count == 0 ? 0.0 : (double) fieldsTotal / count,
                new AbcMetrics(assignments, branches, conditions));
        return new ProjectReport(jarPath.toString(), summary, classes);
    }
}
