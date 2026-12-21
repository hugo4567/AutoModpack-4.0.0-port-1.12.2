package pl.skidam.automodpack_loader_core_forge;

import net.minecraft.launchwrapper.IClassTransformer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

public final class ClientConnectionTransformer implements IClassTransformer {

    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");
    private static final String TARGET_CLASS = "net.minecraft.client.multiplayer.GuiConnecting";
    private static final String SYNC_MANAGER =
            "pl/skidam/automodpack_loader_core_forge/client/ServerModpackSyncManager";
    private static final String CONNECT_DESCRIPTOR = "(Ljava/lang/String;I)V";

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (basicClass == null || !TARGET_CLASS.equals(transformedName)) {
            return basicClass;
        }

        ClassReader reader = new ClassReader(basicClass);
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        boolean[] injected = { false };

        reader.accept(new ClassVisitor(Opcodes.ASM5, writer) {
            @Override
            public MethodVisitor visitMethod(
                    int access,
                    String methodName,
                    String descriptor,
                    String signature,
                    String[] exceptions) {
                MethodVisitor method = super.visitMethod(access, methodName, descriptor, signature, exceptions);
                if (!CONNECT_DESCRIPTOR.equals(descriptor)
                        || !("connect".equals(methodName) || "func_146367_a".equals(methodName))) {
                    return method;
                }

                injected[0] = true;
                return new MethodVisitor(Opcodes.ASM5, method) {
                    @Override
                    public void visitCode() {
                        super.visitCode();
                        super.visitVarInsn(Opcodes.ALOAD, 1);
                        super.visitVarInsn(Opcodes.ILOAD, 2);
                        super.visitMethodInsn(
                                Opcodes.INVOKESTATIC,
                                SYNC_MANAGER,
                                "onConnectionStarting",
                                CONNECT_DESCRIPTOR,
                                false);
                    }
                };
            }
        }, 0);

        if (!injected[0]) {
            LOGGER.warn("Could not find GuiConnecting.connect to start server modpack discovery");
            return basicClass;
        }
        return writer.toByteArray();
    }
}
