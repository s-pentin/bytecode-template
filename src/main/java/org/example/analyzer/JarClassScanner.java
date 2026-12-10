package org.example.analyzer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public final class JarClassScanner {

    private static final int READER_FLAGS = ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES;

    public List<ClassInfo> scanWithMethodNode(Path jarPath) throws IOException {
        return scan(jarPath, this::readTree);
    }

    public List<ClassInfo> scanWithVisitor(Path jarPath) throws IOException {
        return scan(jarPath, this::readVisitor);
    }

    private List<ClassInfo> scan(Path jarPath, Function<ClassReader, ClassInfo> readClass) throws IOException {
        Objects.requireNonNull(jarPath, "jarPath");
        List<ClassInfo> classes = new ArrayList<>();

        try (JarFile jar = new JarFile(jarPath.toFile())) {
            Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                if (entry.isDirectory() || !isClassEntry(entry.getName())) {
                    continue;
                }

                try (InputStream input = jar.getInputStream(entry)) {
                    classes.add(readClass.apply(new ClassReader(input)));
                } catch (IllegalArgumentException | IndexOutOfBoundsException e) {
                    throw new IOException("Invalid class file in JAR: " + entry.getName(), e);
                }
            }
        }

        classes.sort(Comparator.comparing(ClassInfo::name));
        return List.copyOf(classes);
    }

    private ClassInfo readTree(ClassReader reader) {
        ClassNode node = new ClassNode();
        reader.accept(node, READER_FLAGS);

        List<MethodInfo> methods = new ArrayList<>();
        for (MethodNode method : node.methods) {
            methods.add(new MethodInfo(method.name, method.desc, method.access, bridgeTargetDescriptor(node.name, method)));
        }
        return new ClassInfo(node.name, node.superName, node.interfaces, node.access, node.fields.size(), methods, calculateAbc(node));
    }

    private ClassInfo readVisitor(ClassReader reader) {
        ClassInfoVisitor visitor = new ClassInfoVisitor();
        reader.accept(visitor, READER_FLAGS);
        return visitor.toClassInfo();
    }

    private boolean isClassEntry(String entryName) {
        if (!entryName.endsWith(".class")) {
            return false;
        }
        String fileName = entryName.substring(entryName.lastIndexOf('/') + 1);
        return !fileName.equals("module-info.class") && !fileName.equals("package-info.class");
    }

    private AbcMetrics calculateAbc(ClassNode node) {
        long assignments = 0;
        long branches = 0;
        long conditions = 0;

        for (MethodNode method : node.methods) {
            for (AbstractInsnNode instruction : method.instructions) {
                int opcode = instruction.getOpcode();
                if (opcode >= Opcodes.ISTORE && opcode <= Opcodes.ASTORE) {
                    assignments++;
                } else if (opcode >= Opcodes.INVOKEVIRTUAL && opcode <= Opcodes.INVOKEDYNAMIC) {
                    branches++;
                } else if ((opcode >= Opcodes.IFEQ && opcode <= Opcodes.IF_ACMPNE)
                        || opcode == Opcodes.IFNULL || opcode == Opcodes.IFNONNULL
                        || opcode == Opcodes.TABLESWITCH || opcode == Opcodes.LOOKUPSWITCH) {
                    conditions++;
                }
            }
        }
        return new AbcMetrics(assignments, branches, conditions);
    }

    private String bridgeTargetDescriptor(String owner, MethodNode method) {
        if ((method.access & Opcodes.ACC_BRIDGE) == 0) {
            return null;
        }

        for (AbstractInsnNode instruction : method.instructions) {
            if (instruction instanceof MethodInsnNode call
                    && call.owner.equals(owner)
                    && call.name.equals(method.name)
                    && !call.desc.equals(method.desc)) {
                return call.desc;
            }
        }
        return null;
    }
}
