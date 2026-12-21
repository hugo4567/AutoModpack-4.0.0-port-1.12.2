package pl.skidam.automodpack_loader_core_forge.client;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import pl.skidam.automodpack_loader_core_forge.config.ConfigManager;
import pl.skidam.automodpack_loader_core_forge.platforms.CurseForgeAPI;
import pl.skidam.automodpack_loader_core_forge.platforms.ModrinthAPI;
import pl.skidam.automodpack_loader_core_forge.utils.FileDownloadManager;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Gestionnaire de mise à jour des modpacks pour Forge 1.12.2
 */
public class ModpackUpdater {

    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");

    private final FileDownloadManager downloadManager;
    private final ConfigManager.ModpackContent modpackContent;
    private final ConfigManager.ServerModpackContent serverModpackContent;
    private final AtomicInteger failedServerDownloads = new AtomicInteger();
    private Path modpackDir;
    private boolean requiresRestart = false;

    public ModpackUpdater(ConfigManager.ModpackContent modpackContent) {
        this(modpackContent, null);
    }

    public ModpackUpdater(ConfigManager.ServerModpackContent serverModpackContent) {
        this(null, serverModpackContent);
    }

    private ModpackUpdater(
            ConfigManager.ModpackContent modpackContent,
            ConfigManager.ServerModpackContent serverModpackContent) {
        this.modpackContent = modpackContent;
        this.serverModpackContent = serverModpackContent;
        this.downloadManager = new FileDownloadManager(calculateTotalBytes());
    }

    /**
     * Lance la mise à jour du modpack
     */
    public void startUpdate(Path modsDirectory) {
        if (modpackContent == null) {
            throw new IllegalStateException("This updater was created for a server manifest");
        }
        this.modpackDir = modsDirectory;

        try {
            LOGGER.info("Starting modpack update for {}", modpackContent.modpackName);

            Files.createDirectories(modpackDir);

            // Télécharger tous les mods
            for (ConfigManager.ModpackContent.ModFile mod : modpackContent.mods) {
                Path modPath = modpackDir.resolve(mod.name);
                List<String> urls = new ArrayList<>();
                if (mod.url != null && !mod.url.isEmpty()) {
                    urls.add(mod.url);
                }

                // Résolution via APIs si possible
                resolveModUrls(mod, urls);

                if (urls.isEmpty()) {
                    LOGGER.error("No URL found for mod: {}", mod.name);
                    continue;
                }

                downloadManager.downloadFile(
                        modPath,
                        urls,
                        mod.sha1,
                        () -> LOGGER.info("Downloaded mod: {}", mod.name),
                        () -> LOGGER.warn("Failed to download mod: {}", mod.name));
            }

            // Télécharger les fichiers de configuration
            for (ConfigManager.ModpackContent.ConfigFile config : modpackContent.configs) {
                Path configPath = modpackDir.resolve(config.path);
                downloadManager.downloadFile(
                        configPath,
                        config.url,
                        config.sha1,
                        () -> LOGGER.info("Downloaded config: {}", config.path),
                        () -> LOGGER.warn("Failed to download config: {}", config.path));
            }

            LOGGER.info("Modpack update started, {} files to download",
                    modpackContent.mods.size() + modpackContent.configs.size());

        } catch (IOException e) {
            LOGGER.error("Error starting modpack update", e);
        }
    }

    public void startServerUpdate(Path gameDirectory, String manifestUrl) throws IOException {
        if (serverModpackContent == null) {
            throw new IllegalStateException("This updater was created for an external modpack");
        }

        this.modpackDir = gameDirectory.toAbsolutePath().normalize();
        Files.createDirectories(modpackDir);

        for (ConfigManager.ServerModpackFile file : serverModpackContent.list) {
            Path destination = ModpackUtils.resolveManifestFile(modpackDir, file.file);
            if (file.editable && Files.exists(destination)) {
                continue;
            }
            if (Files.isRegularFile(destination)
                    && file.sha1.equalsIgnoreCase(ModpackUtils.calculateSha1(destination))) {
                continue;
            }

            String fileUrl = ModpackUtils.buildServerFileUrl(
                    manifestUrl,
                    serverModpackContent.modpackName,
                    file.file);
            downloadManager.downloadFile(
                    destination,
                    fileUrl,
                    file.sha1,
                    Collections.singletonMap("sha1", file.sha1),
                    () -> LOGGER.info("Downloaded modpack file: {}", file.file),
                    () -> {
                        failedServerDownloads.incrementAndGet();
                        LOGGER.error("Failed to download modpack file: {}", file.file);
                    });
        }
    }

    /**
     * Attend que tous les téléchargements se terminent
     */
    public void waitForDownloads() {
        LOGGER.info("Waiting for all downloads to complete...");
        downloadManager.waitAll();
        LOGGER.info("All downloads completed");
        if (serverModpackContent != null && failedServerDownloads.get() > 0) {
            throw new IllegalStateException(
                    "Failed to download " + failedServerDownloads.get() + " modpack file(s)");
        }
    }

    /**
     * Obtient le pourcentage de progression
     */
    public int getProgress() {
        return downloadManager.getProgress();
    }

    /**
     * Ajoute un listener de progrès
     */
    public void addProgressListener(Runnable listener) {
        downloadManager.addProgressListener(listener);
    }

    /**
     * Vérifie si un redémarrage est requis
     */
    public boolean isRestartRequired() {
        return requiresRestart;
    }

    /**
     * Sauvegarde les métadonnées du modpack
     */
    public void saveModpackMetadata(Path modsDirectory) {
        try {
            Path metadataFile = modsDirectory.resolve("modpack_metadata.json");
            ConfigManager.saveConfig(metadataFile, modpackContent);
            LOGGER.info("Modpack metadata saved");
        } catch (Exception e) {
            LOGGER.error("Error saving modpack metadata", e);
        }
    }

    /**
     * Nettoie les anciens mods qui ne sont plus dans le modpack
     */
    public void cleanupOldMods() {
        try {
            Set<String> currentMods = new HashSet<>();
            for (ConfigManager.ModpackContent.ModFile mod : modpackContent.mods) {
                currentMods.add(mod.name);
            }

            Files.list(modpackDir)
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".jar"))
                    .forEach(p -> {
                        String fileName = p.getFileName().toString();
                        if (!currentMods.contains(fileName)) {
                            try {
                                Files.delete(p);
                                LOGGER.info("Deleted old mod: {}", fileName);
                            } catch (IOException e) {
                                LOGGER.warn("Could not delete old mod: {}", fileName);
                            }
                        }
                    });
        } catch (IOException e) {
            LOGGER.error("Error cleaning up old mods", e);
        }
    }

    private void resolveModUrls(ConfigManager.ModpackContent.ModFile mod, List<String> urls) {
        // Résolution via Modrinth par SHA1
        if (mod.sha1 != null && !mod.sha1.isEmpty()) {
            try {
                ModrinthAPI modrinthInfo = ModrinthAPI.getModInfoFromSHA1(mod.sha1);
                if (modrinthInfo != null && modrinthInfo.downloadUrl != null) {
                    if (!urls.contains(modrinthInfo.downloadUrl)) {
                        urls.add(modrinthInfo.downloadUrl);
                        LOGGER.debug("Resolved mod {} via Modrinth", mod.name);
                    }
                }
            } catch (Exception e) {
                LOGGER.debug("Modrinth resolution failed for {}", mod.name);
            }
        }

        // Résolution via CurseForge par Murmur
        if (mod.murmur != null && !mod.murmur.isEmpty()) {
            try {
                Map<String, String> hashes = new HashMap<>();
                hashes.put(mod.sha1 != null ? mod.sha1 : "unknown", mod.murmur);
                List<CurseForgeAPI> cfInfos = CurseForgeAPI.getModInfosFromFingerPrints(hashes);
                if (cfInfos != null && !cfInfos.isEmpty()) {
                    for (CurseForgeAPI cfInfo : cfInfos) {
                        if (cfInfo.downloadUrl != null && !urls.contains(cfInfo.downloadUrl)) {
                            urls.add(cfInfo.downloadUrl);
                            LOGGER.debug("Resolved mod {} via CurseForge", mod.name);
                        }
                    }
                }
            } catch (Exception e) {
                LOGGER.debug("CurseForge resolution failed for {}", mod.name);
            }
        }
    }

    private long calculateTotalBytes() {
        long total = 0;
        if (serverModpackContent != null) {
            for (ConfigManager.ServerModpackFile file : serverModpackContent.list) {
                try {
                    total += Long.parseLong(file.size);
                } catch (NumberFormatException ignored) {
                    LOGGER.warn("Invalid file size in manifest for {}", file.file);
                }
            }
            return total;
        }
        if (modpackContent != null && modpackContent.mods != null) {
            // Estimation : 10MB par mod en moyenne
            total = (long) modpackContent.mods.size() * 10 * 1024 * 1024;
        }
        return total;
    }
}
