package pl.skidam.automodpack_loader_core_forge.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiYesNo;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import pl.skidam.automodpack_loader_core_forge.screen.ScreenManager;
import pl.skidam.automodpack_loader_core_forge.config.ConfigManager;
import pl.skidam.automodpack_loader_core_forge.server.ServerModpackHttpServer;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/** Discovers and synchronizes a server modpack when the client connects. */
@SideOnly(Side.CLIENT)
public final class ServerModpackSyncManager {

    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");
    private static final ServerModpackSyncManager INSTANCE = new ServerModpackSyncManager();
    private static final Set<String> ACTIVE_SERVERS =
            Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());
    private final ConsentPromptQueue consentPrompts = new ConsentPromptQueue();
    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool(new ThreadFactory() {
        private int threadNumber;

        @Override
        public synchronized Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, "AutoModpack-ServerSync-" + ++threadNumber);
            thread.setDaemon(true);
            return thread;
        }
    });

    private ServerModpackSyncManager() {
    }

    public static ServerModpackSyncManager getInstance() {
        return INSTANCE;
    }

    public static void onConnectionStarting(String host, int serverPort) {
        INSTANCE.discoverServerModpack(host, serverPort);
    }

    private void discoverServerModpack(String host, int serverPort) {
        if (host == null || host.trim().isEmpty() || serverPort < 1 || serverPort >= 65535) {
            LOGGER.warn("Cannot discover AutoModpack service for invalid server address {}:{}", host, serverPort);
            return;
        }

        int downloadPort = serverPort + 1;
        String normalizedHost = host.trim();
        String serverKey = normalizedHost.toLowerCase(Locale.ROOT) + ":" + serverPort;
        if (!ACTIVE_SERVERS.add(serverKey)) {
            return;
        }

        try {
            String manifestUrl = new URL("http", normalizedHost, downloadPort,
                    "/modpack/" + ServerModpackHttpServer.DEFAULT_MODPACK_NAME).toExternalForm();
            EXECUTOR.execute(() -> checkForUpdates(serverKey, manifestUrl));
        } catch (Exception e) {
            ACTIVE_SERVERS.remove(serverKey);
            LOGGER.debug("Could not construct AutoModpack service URL for {}", normalizedHost, e);
        }
    }

    private void checkForUpdates(String serverKey, String manifestUrl) {
        try {
            ConfigManager.ServerModpackContent manifest = ModpackUtils.fetchServerModpackContent(manifestUrl);
            Path gameDirectory = Minecraft.getMinecraft().gameDir.toPath();
            ModpackUtils.validateDiscoveredServerMods(manifest, gameDirectory);
            if (!ModpackUtils.isServerModpackUpdateAvailable(manifest, gameDirectory)) {
                LOGGER.debug("Server modpack at {} is already synchronized", manifestUrl);
                ACTIVE_SERVERS.remove(serverKey);
                return;
            }

            LOGGER.info("Detected server modpack at {} with {} file(s)", manifestUrl, manifest.list.size());
            consentPrompts.add(() -> showConsentDialog(serverKey, manifestUrl, manifest));
        } catch (IOException | RuntimeException e) {
            ACTIVE_SERVERS.remove(serverKey);
            LOGGER.debug("No AutoModpack service available at {}", manifestUrl, e);
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        GuiScreen screen = Minecraft.getMinecraft().currentScreen;
        consentPrompts.showNext(screen instanceof GuiConnecting || screen instanceof GuiYesNo);
    }

    private void showConsentDialog(
            String serverKey,
            String manifestUrl,
            ConfigManager.ServerModpackContent manifest) {
        Minecraft minecraft = Minecraft.getMinecraft();
        GuiScreen previousScreen = minecraft.currentScreen;
        String message = "Le serveur propose " + manifest.list.size()
                + " fichier(s). Les mods sont du code fourni par le serveur et nécessitent un redémarrage."
                + " Voulez-vous les télécharger ?";

        minecraft.displayGuiScreen(new GuiYesNo((accepted, buttonId) -> {
            minecraft.displayGuiScreen(previousScreen);
            if (accepted) {
                EXECUTOR.execute(() -> downloadModpack(serverKey, manifestUrl, manifest));
            } else {
                ACTIVE_SERVERS.remove(serverKey);
            }
        }, "Modpack du serveur détecté", message, "Télécharger", "Refuser", 0));
    }

    private void downloadModpack(
            String serverKey,
            String manifestUrl,
            ConfigManager.ServerModpackContent manifest) {
        try {
            Path gameDirectory = Minecraft.getMinecraft().gameDir.toPath();
            ModpackUtils.validateDiscoveredServerMods(manifest, gameDirectory);
            ModpackUpdater updater = new ModpackUpdater(manifest);
            updater.startServerUpdate(gameDirectory, manifestUrl);
            updater.waitForDownloads();
            Minecraft.getMinecraft().addScheduledTask(() -> notifyUser(
                    "Les mods du serveur ont été téléchargés. Redémarrez Minecraft pour les charger.", false));
        } catch (Exception e) {
            LOGGER.error("Could not synchronize server modpack from {}", manifestUrl, e);
            Minecraft.getMinecraft().addScheduledTask(() -> notifyUser(
                    "Le téléchargement du modpack a échoué : " + e.getMessage(), true));
        } finally {
            ACTIVE_SERVERS.remove(serverKey);
        }
    }

    private void notifyUser(String message, boolean error) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.player != null) {
            minecraft.player.sendMessage(new TextComponentString("§6[AutoModpack] §r" + message));
        } else if (error) {
            ScreenManager.showErrorScreen("AutoModpack", message);
        } else {
            ScreenManager.showSuccessScreen("AutoModpack", message);
        }
    }
}
