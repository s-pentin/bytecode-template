package org.example.analyzer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AbcMetricsTest {
    @TempDir
    Path tempDir;

    @Test
    void countsAllMethodsAndSupportedOpcodesPerClass() throws IOException {
        Path jar = tempDir.resolve("abc.jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            addClass(output, "demo/Measured.class", measuredClass());
            addClass(output, "demo/AbstractClass.class", abstractClass());
        }

        JarClassScanner scanner = new JarClassScanner();
        var classes = scanner.scanWithMethodNode(jar);
        assertEquals(classes, scanner.scanWithVisitor(jar));
        assertEquals(2, classes.size());
        AbcMetrics abc = classes.stream()
                .filter(info -> info.name().equals("demo/Measured"))
                .findFirst().orElseThrow().abc();
        assertEquals(5, abc.assignments()); // xSTORE; IINC is excluded
        assertEquals(5, abc.branches());    // five invocation opcodes
        assertEquals(3, abc.conditions());  // IF, TABLESWITCH, LOOKUPSWITCH
        assertEquals(Math.sqrt(59.0), abc.value(), 1e-12);
        assertEquals(new AbcMetrics(0, 0, 0), classes.stream()
                .filter(info -> info.name().equals("demo/AbstractClass"))
                .findFirst().orElseThrow().abc());
    }

    private static void addClass(JarOutputStream output, String name, byte[] bytes) throws IOException {
        output.putNextEntry(new JarEntry(name));
        output.write(bytes);
        output.closeEntry();
    }

    private static byte[] measuredClass() {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "demo/Measured", null,
                "java/lang/Object", null);

        MethodVisitor init = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitCode();
        init.visitVarInsn(Opcodes.ALOAD, 0);
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        init.visitInsn(Opcodes.RETURN);
        init.visitMaxs(1, 1);
        init.visitEnd();

        MethodVisitor staticInit = writer.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        staticInit.visitCode();
        staticInit.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/System", "nanoTime", "()J", false);
        staticInit.visitInsn(Opcodes.POP2);
        staticInit.visitInsn(Opcodes.RETURN);
        staticInit.visitMaxs(2, 0);
        staticInit.visitEnd();

        MethodVisitor method = writer.visitMethod(Opcodes.ACC_PUBLIC, "measure", "(I)V", null, null);
        method.visitCode();
        method.visitInsn(Opcodes.ICONST_1);
        method.visitVarInsn(Opcodes.ISTORE, 1);
        method.visitInsn(Opcodes.LCONST_0);
        method.visitVarInsn(Opcodes.LSTORE, 2);
        method.visitInsn(Opcodes.FCONST_0);
        method.visitVarInsn(Opcodes.FSTORE, 4);
        method.visitInsn(Opcodes.DCONST_0);
        method.visitVarInsn(Opcodes.DSTORE, 5);
        method.visitInsn(Opcodes.ACONST_NULL);
        method.visitVarInsn(Opcodes.ASTORE, 7);
        method.visitIincInsn(1, 1);

        method.visitLdcInsn("x");
        method.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/String", "length", "()I", false);
        method.visitInsn(Opcodes.POP);
        method.visitInsn(Opcodes.ACONST_NULL);
        method.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/List", "size", "()I", true);
        method.visitInsn(Opcodes.POP);
        Handle bootstrap = new Handle(Opcodes.H_INVOKESTATIC,
                "java/lang/invoke/StringConcatFactory", "makeConcatWithConstants",
                "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/invoke/CallSite;",
                false);
        method.visitLdcInsn("x");
        method.visitInvokeDynamicInsn("makeConcatWithConstants", "(Ljava/lang/String;)Ljava/lang/String;",
                bootstrap, "prefix=\u0001");
        method.visitInsn(Opcodes.POP);

        Label afterIf = new Label();
        method.visitInsn(Opcodes.ICONST_0);
        method.visitJumpInsn(Opcodes.IFEQ, afterIf);
        method.visitLabel(afterIf);
        Label afterGoto = new Label();
        method.visitJumpInsn(Opcodes.GOTO, afterGoto);
        method.visitLabel(afterGoto);
        Label afterTable = new Label();
        method.visitInsn(Opcodes.ICONST_0);
        method.visitTableSwitchInsn(0, 0, afterTable, afterTable);
        method.visitLabel(afterTable);
        Label afterLookup = new Label();
        method.visitInsn(Opcodes.ICONST_0);
        method.visitLookupSwitchInsn(afterLookup, new int[]{1}, new Label[]{afterLookup});
        method.visitLabel(afterLookup);
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(2, 8);
        method.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static byte[] abstractClass() {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT,
                "demo/AbstractClass", null, "java/lang/Object", null);
        writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT, "withoutCode", "()V", null, null)
                .visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }
}
