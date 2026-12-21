package pl.skidam.automodpack_loader_core_forge.server;

import net.minecraft.launchwrapper.IClassTransformer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Intercepte les classes anonymes internes de FMLHandshakeServerState (l'état HELLO,
 * chargé sous un nom {@code FMLHandshakeServerState$N} variable) et injecte un appel à
 * {@link HandshakeSyncManager#onClientModList} juste après la récupération de la liste de
 * mods client ({@code FMLHandshakeMessage.ModList.modList()}), avant la vérification de
 * compatibilité FML ({@code FMLNetworkHandler.checkModList}). Ainsi, quand le client se
 * trouve être incompatible, le service HTTP AutoModpack est déjà restreint aux JARs dont
 * ce client a besoin au moment où le kick est envoyé.
 */
public final class HandshakeTransformer implements IClassTransformer {

    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");

    /**
     * Nom de la classe interne anonyme de l'état HELLO : c'est elle qui reçoit la
     * liste de mods client (HANDSHAKE_CLIENT_TO_SERVER_MODLIST) puis appelle
     * FMLNetworkHandler.checkModList. Les noms internes des classes anonymes
     * d'enum ne sont pas stables (le numéro dépend de l'ordre des états), donc
     * toutes les variantes {@code FMLHandshakeServerState$N} sont acceptées et
     * la bonne méthode est identifiée par son descripteur.
     */
    private static final String TARGET_CLASS_PREFIX =
            "net.minecraftforge.fml.common.network.handshake.FMLHandshakeServerState$";
    private static final String SYNC_MANAGER =
            "pl/skidam/automodpack_loader_core_forge/server/HandshakeSyncManager";
    private static final String HOOK_METHOD = "onClientModList";
    private static final String HOOK_DESCRIPTOR =
            "(Lio/netty/channel/ChannelHandlerContext;Ljava/util/Map;)V";

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (basicClass == null || transformedName == null
                || !transformedName.startsWith(TARGET_CLASS_PREFIX)) {
            return basicClass;
        }

        try {
            ClassReader reader = new ClassReader(basicClass);
            ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            boolean[] injected = { false };

            reader.accept(new ClassVisitor(Opcodes.ASM5, writer) {
                @Override
                public MethodVisitor visitMethod(
                        final int access,
                        final String methodName,
                        final String descriptor,
                        final String signature,
                        final String[] exceptions) {
                    MethodVisitor method = super.visitMethod(access, methodName, descriptor, signature, exceptions);
                    // accept(ChannelHandlerContext, FMLHandshakeMessage, Consumer)
                    String expectedDescriptor = "(Lio/netty/channel/ChannelHandlerContext;"
                            + "Lnet/minecraftforge/fml/common/network/handshake/FMLHandshakeMessage;"
                            + "Ljava/util/function/Consumer;)V";
                    if (!"accept".equals(methodName) || !expectedDescriptor.equals(descriptor)) {
                        return method;
                    }

                    return new MethodVisitor(Opcodes.ASM5, method) {
                        @Override
                        public void visitMethodInsn(int opcode, String owner, String name,
                                                    String desc, boolean itf) {
                            super.visitMethodInsn(opcode, owner, name, desc, itf);

                            boolean isModListGetter = "net/minecraftforge/fml/common/network/"
                                            .concat("handshake/FMLHandshakeMessage$ModList")
                                            .equals(owner)
                                    && ("modList".equals(name) || "func_188443_a".equals(name))
                                    && "()Ljava/util/Map;".equals(desc);
                            if (!isModListGetter) {
                                return;
                            }
                            // Juste après client.modList() la pile contient [..., Map].
                            // On duplique la Map et la passe au gestionnaire AutoModpack
                            // pour restreindre le service HTTP avant le kick FML.
                            super.visitInsn(Opcodes.DUP);
                            super.visitVarInsn(Opcodes.ALOAD, 1);
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, SYNC_MANAGER,
                                    HOOK_METHOD, HOOK_DESCRIPTOR, false);
                            injected[0] = true;
                        }
                    };
                }
            }, 0);

            if (injected[0]) {
                LOGGER.info("AutoModpack handshake hook injected into {}", transformedName);
                return writer.toByteArray();
            }
        } catch (Throwable t) {
            LOGGER.error("AutoModpack failed to transform {}; keeping untransformed class",
                    transformedName, t);
        }
        return basicClass;
    }
}