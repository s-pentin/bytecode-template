package org.example.analyzer;

import org.objectweb.asm.Opcodes;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class OverriddenMethodsCalculator {

    public Map<String, Integer> calculate(List<ClassInfo> classes) {
        Map<String, ClassInfo> byName = new HashMap<>();
        for (ClassInfo info : classes) {
            byName.put(info.name(), info);
        }

        Map<String, Integer> counts = new HashMap<>();
        for (ClassInfo info : classes) {
            if ((info.access() & Opcodes.ACC_INTERFACE) != 0) {
                continue;
            }

            Set<String> inherited = inheritedSignatures(info, byName);
            Set<String> bridgeTargets = overridingBridgeTargets(info.methods(), inherited);
            int count = 0;
            for (MethodInfo method : info.methods()) {
                if (isCandidate(method) && (inherited.contains(signature(method))
                        || bridgeTargets.contains(method.name() + method.descriptor()))) {
                    count++;
                }
            }
            counts.put(info.name(), count);
        }
        return Map.copyOf(counts);
    }

    private Set<String> inheritedSignatures(ClassInfo target, Map<String, ClassInfo> byName) {
        Set<String> signatures = new HashSet<>();
        Set<String> visited = new HashSet<>();
        Deque<String> pending = new ArrayDeque<>();

        if (target.superName() != null) {
            pending.add(target.superName());
        }
        pending.addAll(target.interfaces());

        while (!pending.isEmpty()) {
            String name = pending.removeFirst();
            if (!visited.add(name)) {
                continue;
            }

            ClassInfo ancestor = byName.get(name);
            if (ancestor == null) {
                continue;
            }

            for (MethodInfo method : ancestor.methods()) {
                if (isCandidate(method) && isInheritedBy(method, ancestor, target)) {
                    signatures.add(signature(method));
                }
            }

            if (ancestor.superName() != null) {
                pending.add(ancestor.superName());
            }
            pending.addAll(ancestor.interfaces());
        }
        return signatures;
    }

    private boolean isCandidate(MethodInfo method) {
        int excluded = Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC | Opcodes.ACC_BRIDGE;

        return !method.name().equals("<init>") && !method.name().equals("<clinit>") && (method.access() & excluded) == 0;
    }

    private boolean isInheritedBy(MethodInfo method, ClassInfo owner, ClassInfo target) {
        int access = method.access();
        if ((access & Opcodes.ACC_FINAL) != 0) {
            return false;
        }

        if ((access & (Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED)) != 0) {
            return true;
        }

        return packageName(owner.name()).equals(packageName(target.name()));
    }

    private String packageName(String internalName) {
        int slash = internalName.lastIndexOf('/');
        return slash < 0 ? "" : internalName.substring(0, slash);
    }

    private String signature(MethodInfo method) {
        String descriptor = method.descriptor();
        return method.name() + descriptor.substring(0, descriptor.indexOf(')') + 1);
    }

    private Set<String> overridingBridgeTargets(List<MethodInfo> methods, Set<String> inherited) {
        Set<String> targets = new HashSet<>();
        for (MethodInfo method : methods) {
            if (method.bridgeTargetDescriptor() != null && inherited.contains(signature(method))) {
                targets.add(method.name() + method.bridgeTargetDescriptor());
            }
        }
        return targets;
    }
}
