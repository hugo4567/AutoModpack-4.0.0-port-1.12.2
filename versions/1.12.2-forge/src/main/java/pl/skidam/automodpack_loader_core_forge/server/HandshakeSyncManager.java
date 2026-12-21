package pl.skidam.automodpack_loader_core_forge.server;

import io.netty.channel.ChannelHandlerContext;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.internal.NetworkModHolder;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Intercepte la liste de mods envoyée par le client pendant le handshake FML
 * (étape HANDSHAKE_CLIENT_TO_SERVER_MODLIST de FMLHandshakeServerState).
 * Pour chaque mod client absent ou incompatible, le mod serveur correspondant est
 * résolu via ModContainer.getSource(), puis le service HTTP AutoModpack est
 * restreint aux JARs réellement nécessaires à ce client.
 */
public final class HandshakeSyncManager {

    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");
    private static final HandshakeSyncManager INSTANCE = new HandshakeSyncManager();

    /** Champ privé de NetworkModHolder contenant le ModContainer (résolution du fichier source). */
    private static final Field HOLDER_CONTAINER_FIELD = findContainerField();

    private ServerModpackHttpServer httpServer;

    private HandshakeSyncManager() {
    }

    public static HandshakeSyncManager getInstance() {
        return INSTANCE;
    }

    private static Field findContainerField() {
        try {
            Field field = NetworkModHolder.class.getDeclaredField("container");
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException e) {
            LOGGER.warn("NetworkModHolder.container field not found; per-mod file resolution disabled", e);
            return null;
        }
    }

    public synchronized void attach(ServerModpackHttpServer server) {
        this.httpServer = server;
        if (server != null) {
            server.setHandshakeAware(true);
            LOGGER.info("AutoModpack handshake hook attached to the server file service");
        }
    }

    public synchronized void detach() {
        ServerModpackHttpServer server = this.httpServer;
        this.httpServer = null;
        if (server != null) {
            server.setHandshakeAware(false);
        }
    }

    /**
     * Appelé depuis FMLHandshakeServerState juste après réception de la liste de mods client.
     * Ne lève jamais d'exception : le handshake FML doit se poursuivre normalement.
     */
    public void onClientModList(ChannelHandlerContext ctx, Map<String, String> clientMods) {
        try {
            handleModList(clientMods);
        } catch (Throwable t) {
            LOGGER.warn("AutoModpack could not process the client mod list", t);
        }
    }

    private void handleModList(Map<String, String> clientMods) {
        Map<String, String> safeMods = clientMods == null
                ? new LinkedHashMap<>() : new LinkedHashMap<>(clientMods);

        // 1. Détection des mods manquants/incompatibles (NetworkRegistry/NetworkModHolder).
        Set<String> missingMods = detectMissingMods(safeMods);
        if (missingMods.isEmpty()) {
            LOGGER.debug("Client mod list is compatible with the server; no synchronization needed");
            return;
        }

        // 2. Association mod -> fichier JAR via ModContainer.getSource().
        Set<String> requiredJars = resolveSourceFiles(missingMods);
        if (requiredJars.isEmpty()) {
            LOGGER.warn("Missing mods {} have no resolvable server JAR source", missingMods);
            return;
        }

        // 3. Restreindre le service HTTP aux JARs requis par ce client : le client
        //    AutoModpack télécharge automatiquement via le protocole HTTP existant.
        ServerModpackHttpServer server = this.httpServer;
        if (server != null) {
            server.prepareForClient(safeMods);
        }

        LOGGER.info("Client is missing mod(s) {} served by JAR(s) {}; "
                        + "AutoModpack file service restricted to the required JARs",
                missingMods, requiredJars);
    }

    /** Applique les mêmes vérifications que le handshake FML (checkCompatible, Side.CLIENT). */
    Set<String> detectMissingMods(Map<String, String> clientMods) {
        Set<String> missing = new LinkedHashSet<>();
        for (Map.Entry<ModContainer, NetworkModHolder> entry
                : NetworkRegistry.INSTANCE.registry().entrySet()) {
            if (entry.getValue() == null
                    || entry.getValue().checkCompatible(clientMods, Side.CLIENT) != null) {
                missing.add(entry.getKey().getModId());
            }
        }
        return missing;
    }

    /** Résout les fichiers JAR serveur contenant les mods manquants (ModContainer.getSource()). */
    Set<String> resolveSourceFiles(Set<String> modIds) {
        Set<String> jars = new LinkedHashSet<>();
        Set<String> seen = new HashSet<>();
        for (ModContainer container : Loader.instance().getActiveModList()) {
            if (!modIds.contains(container.getModId()) || !seen.add(container.getModId())) {
                continue;
            }
            Path source = sourceOf(container);
            if (source != null) {
                jars.add(source.getFileName().toString());
            } else {
                LOGGER.warn("Mod {} has no file source; it cannot be synchronized automatically",
                        container.getModId());
            }
        }
        return jars;
    }

    private Path sourceOf(ModContainer container) {
        if (container.getSource() == null) {
            return null;
        }
        try {
            return container.getSource().toPath();
        } catch (Exception e) {
            return null;
        }
    }
}