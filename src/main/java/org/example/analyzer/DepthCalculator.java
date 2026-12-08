package org.example.analyzer;

import org.objectweb.asm.Opcodes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class DepthCalculator {

    public Map<String, Integer> calculate(List<ClassInfo> classes) {
        Map<String, ClassInfo> byName = new HashMap<>();
        for (ClassInfo info : classes) {
            if ((info.access() & Opcodes.ACC_INTERFACE) == 0) {
                byName.put(info.name(), info);
            }
        }

        Map<String, Integer> depths = new HashMap<>();
        for (String name : byName.keySet()) {
            if (depths.containsKey(name)) {
                continue;
            }

            List<String> path = new ArrayList<>();
            Set<String> onPath = new HashSet<>();
            String current = name;
            int parentDepth;
            while (true) {
                Integer knownDepth = depths.get(current);
                if (knownDepth != null) {
                    parentDepth = knownDepth;
                    break;
                }
                ClassInfo info = byName.get(current);
                if (info == null) {
                    parentDepth = -1;
                    break;
                }
                if (!onPath.add(current)) {
                    throw new IllegalArgumentException("Inheritance cycle detected at " + current);
                }
                path.add(current);
                current = info.superName();
            }

            for (int i = path.size() - 1; i >= 0; i--) {
                parentDepth++;
                depths.put(path.get(i), parentDepth);
            }
        }
        return Map.copyOf(depths);
    }
}
