package org.example.analyzer;

import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.util.ArrayList;
import java.util.List;

final class ClassInfoVisitor extends ClassVisitor {

    private final List<MethodInfo> methods = new ArrayList<>();
    private String className;
    private String superName;
    private List<String> interfaces = List.of();
    private int access;
    private int fieldCount;
    private long assignments;
    private long branches;
    private long conditions;

    ClassInfoVisitor() {
        super(Opcodes.ASM9);
    }

    @Override
    public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
        this.className = name;
        this.superName = superName;
        this.interfaces = interfaces == null ? List.of() : List.of(interfaces);
        this.access = access;
    }

    @Override
    public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
        fieldCount++;
        return null;
    }

    @Override
    public MethodVisitor visitMethod(int methodAccess, String methodName, String methodDescriptor, String signature, String[] exceptions) {
        boolean bridge = (methodAccess & Opcodes.ACC_BRIDGE) != 0;

        return new MethodVisitor(Opcodes.ASM9) {
            private String targetDescriptor;

            @Override
            public void visitVarInsn(int opcode, int index) {
                if (opcode >= Opcodes.ISTORE && opcode <= Opcodes.ASTORE) {
                    assignments++;
                }
            }

            @Override
            public void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean isInterface) {
                branches++;
                if (bridge && targetDescriptor == null && owner.equals(className) && name.equals(methodName) && !descriptor.equals(methodDescriptor)) {
                    targetDescriptor = descriptor;
                }
            }

            @Override
            public void visitInvokeDynamicInsn(String name, String descriptor, Handle bootstrapMethod, Object... bootstrapArguments) {
                branches++;
            }

            @Override
            public void visitJumpInsn(int opcode, Label label) {
                if ((opcode >= Opcodes.IFEQ && opcode <= Opcodes.IF_ACMPNE) || opcode == Opcodes.IFNULL || opcode == Opcodes.IFNONNULL) {
                    conditions++;
                }
            }

            @Override
            public void visitTableSwitchInsn(int min, int max, Label defaultLabel, Label... labels) {
                conditions++;
            }

            @Override
            public void visitLookupSwitchInsn(Label defaultLabel, int[] keys, Label[] labels) {
                conditions++;
            }

            @Override
            public void visitEnd() {
                methods.add(new MethodInfo(methodName, methodDescriptor, methodAccess, targetDescriptor));
            }
        };
    }

    ClassInfo toClassInfo() {
        return new ClassInfo(className, superName, interfaces, access, fieldCount, methods, new AbcMetrics(assignments, branches, conditions));
    }
}
