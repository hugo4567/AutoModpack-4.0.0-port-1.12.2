package pl.skidam.automodpack_loader_core_forge;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientConnectionTransformerTest {

    private static final String TARGET_CLASS = "net.minecraft.client.multiplayer.GuiConnecting";
    private static final String SYNC_MANAGER =
            "pl/skidam/automodpack_loader_core_forge/client/ServerModpackSyncManager";

    @Test
    void injectsDiscoveryIntoDeobfuscatedConnectionMethod() {
        assertDiscoveryInjected("connect");
    }

    @Test
    void injectsDiscoveryIntoSrgConnectionMethod() {
        assertDiscoveryInjected("func_146367_a");
    }

    private void assertDiscoveryInjected(String methodName) {
        byte[] originalClass = createGuiConnectingClass(methodName);
        byte[] transformedClass = new ClientConnectionTransformer().transform(
                TARGET_CLASS,
                TARGET_CLASS,
                originalClass);

        assertNotSame(originalClass, transformedClass);
        assertTrue(containsDiscoveryCall(transformedClass));
    }

    private byte[] createGuiConnectingClass(String methodName) {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, TARGET_CLASS.replace('.', '/'), null,
                "java/lang/Object", null);

        MethodVisitor constructor = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        constructor.visitCode();
        constructor.visitVarInsn(Opcodes.ALOAD, 0);
        constructor.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        constructor.visitInsn(Opcodes.RETURN);
        constructor.visitMaxs(1, 1);
        constructor.visitEnd();

        MethodVisitor connect = writer.visitMethod(Opcodes.ACC_PRIVATE, methodName,
                "(Ljava/lang/String;I)V", null, null);
        connect.visitCode();
        connect.visitInsn(Opcodes.RETURN);
        connect.visitMaxs(0, 3);
        connect.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private boolean containsDiscoveryCall(byte[] transformedClass) {
        boolean[] found = { false };
        new ClassReader(transformedClass).accept(new ClassVisitor(Opcodes.ASM5) {
            @Override
            public MethodVisitor visitMethod(
                    int access,
                    String name,
                    String descriptor,
                    String signature,
                    String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM5) {
                    @Override
                    public void visitMethodInsn(
                            int opcode,
                            String owner,
                            String calledMethod,
                            String calledDescriptor,
                            boolean isInterface) {
                        if (opcode == Opcodes.INVOKESTATIC
                                && SYNC_MANAGER.equals(owner)
                                && "onConnectionStarting".equals(calledMethod)
                                && "(Ljava/lang/String;I)V".equals(calledDescriptor)) {
                            found[0] = true;
                        }
                    }
                };
            }
        }, 0);
        return found[0];
    }
}
