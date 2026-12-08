package org.example.analyzer;

public record MethodInfo(String name, String descriptor, int access, String bridgeTargetDescriptor) {

    public MethodInfo(String name, String descriptor, int access) {
        this(name, descriptor, access, null);
    }
}
