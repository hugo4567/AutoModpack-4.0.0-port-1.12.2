package pl.skidam.automodpack_loader_core_forge.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

/**
 * Gestionnaire de configuration JSON pour AutoModpack
 */
public class ConfigManager {

    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /**
     * Charge un fichier de configuration JSON
     */
    public static <T> T loadConfig(Path configFile, Class<T> clazz) {
        try {
            if (!Files.exists(configFile)) {
                LOGGER.warn("Config file not found: {}", configFile);
                return clazz.getDeclaredConstructor().newInstance();
            }

            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(new FileInputStream(configFile.toFile()), "UTF-8"))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line).append("\n");
                }
            }

            String json = sb.toString();
            return GSON.fromJson(json, clazz);
        } catch (Exception e) {
            LOGGER.error("Error loading config from {}: {}", configFile, e.getMessage());
            try {
                return clazz.getDeclaredConstructor().newInstance();
            } catch (Exception e2) {
                return null;
            }
        }
    }

    /**
     * Sauvegarde une configuration en JSON
     */
    public static void saveConfig(Path configFile, Object config) {
        try {
            Files.createDirectories(configFile.getParent());
            String json = GSON.toJson(config);
            try (BufferedWriter writer = new BufferedWriter(
                    new OutputStreamWriter(new FileOutputStream(configFile.toFile()), "UTF-8"))) {
                writer.write(json);
            }
            LOGGER.info("Config saved to {}", configFile);
        } catch (IOException e) {
            LOGGER.error("Error saving config to {}: {}", configFile, e.getMessage());
        }
    }

    /**
     * Configuration client pour AutoModpack
     */
    public static class ClientConfig {
        public boolean enabled = true;
        public String selectedModpack = "";
        public Map<String, String> installedModpacks = new HashMap<>();
        public boolean autoUpdate = true;
        public boolean selfUpdater = true;
        public boolean showChangelogOnUpdate = true;
    }

    /**
     * Configuration serveur pour AutoModpack
     */
    public static class ServerConfig {
        public boolean enabled = true;
        public String modpackUrl = "";
        public boolean autoUpdate = true;
        public boolean selfUpdater = true;
        public boolean forceClientModpack = false;
    }

    /**
     * Contenu d'un modpack (métadonnées)
     */
    public static class ModpackContent {
        public String modpackName = "";
        public String mcVersion = "";
        public String modpackVersion = "1.0.0";
        public String description = "";
        public List<ModFile> mods = new ArrayList<>();
        public List<ConfigFile> configs = new ArrayList<>();

        public static class ModFile {
            public String name;
            public String url;
            public String sha1;
            public String murmur;
            public boolean required = true;
        }

        public static class ConfigFile {
            public String path;
            public String url;
            public String sha1;
            public boolean editable = true;
        }
    }

    public static class ServerModpackContent {
        public String modpackName = "";
        public List<ServerModpackFile> list = new ArrayList<>();
    }

    public static class ServerModpackFile {
        public String file = "";
        public String sha1 = "";
        public String size = "0";
        public String type = "file";
        public boolean editable;
    }

    /**
     * Configuration du modpack pour le serveur
     */
    public static class ModpackConfig {
        public List<ModpackEntry> modpacks = new ArrayList<>();
    }

    public static class ModpackEntry {
        public String name = "";
        public boolean enabled = true;
        public String url = "";
        public String version = "";
    }

    /**
     * Charge la configuration du modpack
     */
    public ModpackConfig loadModpackConfig() {
        Path configFile = Paths.get("automodpack", "modpack-config.json");
        return loadConfig(configFile, ModpackConfig.class);
    }
}
