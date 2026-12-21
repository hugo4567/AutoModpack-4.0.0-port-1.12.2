package pl.skidam.automodpack_loader_core_forge.preload;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import pl.skidam.automodpack_loader_core_forge.config.ConfigManager;
import pl.skidam.automodpack_loader_core_forge.client.ModpackUpdater;
import pl.skidam.automodpack_loader_core_forge.client.ModpackUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Système de préchargement pour initialiser AutoModpack avant le démarrage du
 * jeu
 */
public class Preload {

    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");
    private static final ConfigManager configManager = new ConfigManager();
    private static boolean initialized = false;

    /**
     * Initialise le système de préchargement
     */
    public static void init() {
        if (initialized) {
            LOGGER.debug("Preload already initialized");
            return;
        }

        try {
            LOGGER.info("Initializing AutoModpack Preload system...");

            Path configDir = Paths.get(System.getProperty("user.dir"), "config", "automodpack");
            Path modsDir = Paths.get(System.getProperty("user.dir"), "mods");

            Files.createDirectories(configDir);
            Files.createDirectories(modsDir);

            // Charger la configuration client
            ConfigManager.ClientConfig clientConfig = configManager.loadConfig(
                    configDir.resolve("automodpack_client.json"),
                    ConfigManager.ClientConfig.class);

            if (clientConfig == null) {
                LOGGER.info("Creating default client configuration");
                clientConfig = createDefaultClientConfig();
            }
            if (clientConfig.installedModpacks == null) {
                clientConfig.installedModpacks = new java.util.HashMap<>();
            }
            if (!clientConfig.enabled) {
                LOGGER.info("AutoModpack is disabled in the client configuration");
                initialized = true;
                return;
            }

            // Vérifier les mises à jour du modpack
            if (clientConfig.autoUpdate) {
                checkForModpackUpdates(clientConfig, configDir, modsDir);
            }

            // Charger les mods du modpack
            loadInstalledModpack(modsDir);

            initialized = true;
            LOGGER.info("AutoModpack Preload initialized successfully");

        } catch (Exception e) {
            LOGGER.error("Error initializing AutoModpack Preload", e);
            throw new IllegalStateException("Could not prepare the selected modpack", e);
        }
    }

    /**
     * Crée une configuration client par défaut
     */
    private static ConfigManager.ClientConfig createDefaultClientConfig() {
        ConfigManager.ClientConfig config = new ConfigManager.ClientConfig();
        config.enabled = true;
        config.selectedModpack = null;
        config.autoUpdate = true;
        config.selfUpdater = true;
        config.showChangelogOnUpdate = true;
        return config;
    }

    /**
     * Vérifie les mises à jour du modpack
     */
    private static void checkForModpackUpdates(
            ConfigManager.ClientConfig config,
            Path configDir,
            Path modsDir) {
        try {
            if (config.selectedModpack == null || config.selectedModpack.trim().isEmpty()) {
                LOGGER.debug("No modpack selected, skipping update check");
                return;
            }

            LOGGER.info("Checking for modpack updates...");

            // Récupérer l'URL du modpack depuis la liste installée
            String modpackUrl = null;
            if (config.installedModpacks != null && config.installedModpacks.containsKey(config.selectedModpack)) {
                modpackUrl = config.installedModpacks.get(config.selectedModpack);
            }

            if (modpackUrl == null || modpackUrl.trim().isEmpty()) {
                LOGGER.warn("Modpack URL not found for: {}", config.selectedModpack);
                return;
            }

            if (ModpackUtils.isAutoModpackServerUrl(modpackUrl)) {
                ConfigManager.ServerModpackContent serverContent =
                        ModpackUtils.fetchServerModpackContent(modpackUrl);
                Path gameDirectory = Paths.get(System.getProperty("user.dir"));

                if (ModpackUtils.isServerModpackUpdateAvailable(serverContent, gameDirectory)) {
                    LOGGER.info("AutoModpack server update available; downloading files before Forge scans mods");
                    ModpackUpdater updater = new ModpackUpdater(serverContent);
                    updater.startServerUpdate(gameDirectory, modpackUrl);
                    updater.waitForDownloads();
                    LOGGER.info("AutoModpack server modpack synchronized successfully");
                } else {
                    LOGGER.info("AutoModpack server modpack is up to date");
                }
                return;
            }

            // Vérifier si une mise à jour est disponible
            if (ModpackUtils.isUpdateAvailable(modpackUrl, modsDir)) {
                LOGGER.info("Modpack update available!");

                // Télécharger le contenu du modpack
                ConfigManager.ModpackContent modpackContent = ModpackUtils.fetchModpackContent(modpackUrl);
                if (modpackContent != null) {
                    // Créer et exécuter le téléchargement
                    ModpackUpdater updater = new ModpackUpdater(modpackContent);
                    updater.startUpdate(modsDir);
                    updater.waitForDownloads();

                    LOGGER.info("Modpack updated successfully");
                } else {
                    LOGGER.warn("Could not fetch modpack content");
                }
            } else {
                LOGGER.info("Modpack is up to date");
            }

        } catch (Exception e) {
            LOGGER.error("Error checking for modpack updates", e);
            throw new IllegalStateException("Could not synchronize the selected modpack", e);
        }
    }

    /**
     * Charge le modpack installé
     */
    private static void loadInstalledModpack(Path modsDir) {
        try {
            Files.createDirectories(modsDir);
            LOGGER.info("Modpack files are ready for Forge discovery in {}", modsDir);
        } catch (Exception e) {
            LOGGER.error("Error preparing modpack directory", e);
            throw new IllegalStateException("Could not prepare modpack directory", e);
        }
    }

    /**
     * Initialise les mises à jour du mod lui-même
     */
    public static void checkSelfUpdates() {
        try {
            LOGGER.info("Checking for AutoModpack self-updates...");

            // Cette méthode devrait être appelée en arrière-plan
            // pour ne pas bloquer le démarrage du jeu

            String currentVersion = "4.0.0-beta13-for-1.12.2";
            String latestVersion = null; // SelfUpdater.getLatestVersion();

            if (latestVersion != null && !latestVersion.equals(currentVersion)) {
                LOGGER.info("AutoModpack update available: {} -> {}", currentVersion, latestVersion);
                // Les mises à jour automatiques ne sont pas implémentées pour 1.12.2
                // car cela nécessiterait des permissions d'écriture sur le JAR chargé
            }
        } catch (Exception e) {
            LOGGER.warn("Error checking for self-updates: {}", e.getMessage());
        }
    }

    /**
     * Retourne si le préchargement est initialisé
     */
    public static boolean isInitialized() {
        return initialized;
    }

    /**
     * Réinitialise le système de préchargement
     */
    public static void reset() {
        initialized = false;
        LOGGER.info("Preload system reset");
    }
}
