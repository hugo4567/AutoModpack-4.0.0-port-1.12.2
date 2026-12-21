package pl.skidam.automodpack_loader_core_forge.client;

import com.google.gson.JsonObject;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import pl.skidam.automodpack_loader_core_forge.config.ConfigManager;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/**
 * Utilitaires pour la gestion des modpacks
 */
public class ModpackUtils {

    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");
    private static final int TIMEOUT = 30000; // 30 secondes
    private static final Gson GSON = new GsonBuilder().create();

    public static boolean isAutoModpackServerUrl(String link) {
        try {
            String path = new URL(link).getPath();
            while (path.endsWith("/") && !path.isEmpty()) {
                path = path.substring(0, path.length() - 1);
            }
            String[] segments = path.split("/");
            return segments.length == 3
                    && "modpack".equals(segments[1])
                    && !segments[2].isEmpty();
        } catch (Exception e) {
            return false;
        }
    }

    public static ConfigManager.ServerModpackContent fetchServerModpackContent(String link) throws IOException {
        if (!isAutoModpackServerUrl(link)) {
            throw new IllegalArgumentException("Expected an AutoModpack /modpack/{name} URL");
        }

        HttpURLConnection connection = (HttpURLConnection) new URL(link).openConnection();
        connection.setConnectTimeout(TIMEOUT);
        connection.setReadTimeout(TIMEOUT);
        connection.setRequestProperty("User-Agent", "AutoModpack/1.12.2");

        try {
            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new IOException("Manifest request returned HTTP " + responseCode);
            }

            ConfigManager.ServerModpackContent content;
            try (Reader reader = new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)) {
                content = GSON.fromJson(reader, ConfigManager.ServerModpackContent.class);
            } catch (RuntimeException e) {
                throw new IOException("Could not parse modpack manifest", e);
            }

            validateServerManifest(content, link);
            return content;
        } finally {
            connection.disconnect();
        }
    }

    public static boolean isServerModpackUpdateAvailable(
            ConfigManager.ServerModpackContent content,
            Path gameDirectory) throws IOException {
        validateServerManifest(content, null);
        for (ConfigManager.ServerModpackFile item : content.list) {
            Path destination = resolveManifestFile(gameDirectory, item.file);
            if (item.editable && Files.exists(destination)) {
                continue;
            }
            if (!Files.isRegularFile(destination)
                    || !item.sha1.equalsIgnoreCase(calculateSha1(destination))) {
                return true;
            }
        }
        return false;
    }

    public static void validateDiscoveredServerMods(ConfigManager.ServerModpackContent content, Path gameDirectory)
            throws IOException {
        validateServerManifest(content, null);
        Path modsDirectory = gameDirectory.toAbsolutePath().normalize().resolve("mods");
        if (Files.isSymbolicLink(modsDirectory)
                || (Files.exists(modsDirectory, LinkOption.NOFOLLOW_LINKS)
                && !modsDirectory.toRealPath().equals(gameDirectory.toRealPath().resolve("mods")))) {
            throw new IOException("The mods directory must not redirect outside the game directory");
        }
        for (ConfigManager.ServerModpackFile item : content.list) {
            String path = item.file;
            if (!path.startsWith("/mods/") || path.substring(6).contains("/")
                    || path.indexOf('\\') >= 0 || !path.toLowerCase(Locale.ROOT).endsWith(".jar")) {
                throw new IOException("Server manifest may only contain JARs directly inside mods");
            }
            if (Files.isSymbolicLink(resolveManifestFile(gameDirectory, path))) {
                throw new IOException("Server mod destination must not be a symbolic link");
            }
        }
    }

    public static Path resolveManifestFile(Path gameDirectory, String manifestPath) {
        if (manifestPath == null || !manifestPath.startsWith("/")) {
            throw new IllegalArgumentException("Manifest file path must start with '/': " + manifestPath);
        }

        String relativePath = manifestPath.substring(1).replace('\\', '/');
        String[] segments = relativePath.split("/", -1);
        for (String segment : segments) {
            if (segment.isEmpty() || ".".equals(segment) || "..".equals(segment)) {
                throw new IllegalArgumentException("Invalid manifest file path: " + manifestPath);
            }
        }

        Path root = gameDirectory.toAbsolutePath().normalize();
        Path destination = root.resolve(relativePath).normalize();
        if (!destination.startsWith(root)) {
            throw new IllegalArgumentException("Manifest file is outside the game directory: " + manifestPath);
        }
        return destination;
    }

    public static String buildServerFileUrl(
            String manifestUrl,
            String modpackName,
            String manifestPath) throws IOException {
        if (!isAutoModpackServerUrl(manifestUrl)) {
            throw new IllegalArgumentException("Expected an AutoModpack /modpack/{name} URL");
        }
        resolveManifestFile(Paths.get("."), manifestPath);
        if (!modpackName.equals(getModpackNameFromUrl(manifestUrl))) {
            throw new IOException("Manifest modpack name does not match the requested modpack");
        }

        URL base = new URL(manifestUrl);
        String relativePath = manifestPath.substring(1).replace('\\', '/');
        StringBuilder encodedPath = new StringBuilder("/file/")
                .append(encodePathSegment(modpackName));
        for (String segment : relativePath.split("/")) {
            encodedPath.append('/').append(encodePathSegment(segment));
        }

        return new URL(base.getProtocol(), base.getHost(), base.getPort(), encodedPath.toString())
                .toExternalForm();
    }

    public static String calculateSha1(Path file) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            try (InputStream input = Files.newInputStream(file)) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    digest.update(buffer, 0, read);
                }
            }

            StringBuilder result = new StringBuilder();
            for (byte value : digest.digest()) {
                result.append(String.format("%02x", value & 0xff));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 is not available", e);
        }
    }

    private static void validateServerManifest(
            ConfigManager.ServerModpackContent content,
            String manifestUrl) throws IOException {
        if (content == null || content.list == null
                || content.modpackName == null
                || content.modpackName.trim().isEmpty()
                || ".".equals(content.modpackName)
                || "..".equals(content.modpackName)
                || content.modpackName.contains("/")
                || content.modpackName.contains("\\")) {
            throw new IOException("Invalid modpack manifest metadata");
        }

        if (manifestUrl != null
                && !content.modpackName.equals(getModpackNameFromUrl(manifestUrl))) {
            throw new IOException("Manifest modpack name does not match the requested modpack");
        }

        Set<String> paths = new HashSet<>();
        for (ConfigManager.ServerModpackFile item : content.list) {
            if (item == null || item.sha1 == null || !item.sha1.matches("(?i)[0-9a-f]{40}")) {
                throw new IOException("Manifest contains an invalid SHA-1");
            }
            try {
                resolveManifestFile(Paths.get("."), item.file);
            } catch (IllegalArgumentException e) {
                throw new IOException("Manifest contains an invalid file path", e);
            }
            if (!paths.add(item.file)) {
                throw new IOException("Manifest contains a duplicate file path: " + item.file);
            }
        }
    }

    private static String getModpackNameFromUrl(String link) throws IOException {
        String[] segments = new URL(link).getPath().split("/");
        try {
            return URLDecoder.decode(segments[2].replace("+", "%2B"), "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException("UTF-8 is not available", e);
        }
    }

    private static String encodePathSegment(String segment) throws IOException {
        try {
            return URLEncoder.encode(segment, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException("UTF-8 is not available", e);
        }
    }

    /**
     * Télécharge et parse le contenu d'un modpack à partir d'une URL
     */
    public static ConfigManager.ModpackContent fetchModpackContent(String url) {
        try {
            LOGGER.info("Fetching modpack content from: {}", url);

            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(TIMEOUT);
            conn.setReadTimeout(TIMEOUT);
            conn.setRequestProperty("User-Agent", "AutoModpack/1.0");

            if (conn.getResponseCode() != 200) {
                LOGGER.error("Failed to fetch modpack content: HTTP {}", conn.getResponseCode());
                return null;
            }

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }

                JsonObject json = new com.google.gson.JsonParser().parse(response.toString()).getAsJsonObject();
                return parseModpackContent(json);
            } finally {
                conn.disconnect();
            }
        } catch (Exception e) {
            LOGGER.error("Error fetching modpack content from {}: {}", url, e.getMessage());
            return null;
        }
    }

    /**
     * Parse un objet JSON en ConfigManager.ModpackContent
     */
    private static ConfigManager.ModpackContent parseModpackContent(JsonObject json) {
        try {
            ConfigManager.ModpackContent content = new ConfigManager.ModpackContent();

            if (json.has("modpackName")) {
                content.modpackName = json.get("modpackName").getAsString();
            }
            if (json.has("mcVersion")) {
                content.mcVersion = json.get("mcVersion").getAsString();
            }
            if (json.has("modpackVersion")) {
                content.modpackVersion = json.get("modpackVersion").getAsString();
            }
            if (json.has("description")) {
                content.description = json.get("description").getAsString();
            }

            // Parser les mods
            if (json.has("mods") && json.get("mods").isJsonArray()) {
                json.getAsJsonArray("mods").forEach(element -> {
                    JsonObject modJson = element.getAsJsonObject();
                    ConfigManager.ModpackContent.ModFile mod = new ConfigManager.ModpackContent.ModFile();
                    mod.name = modJson.get("name").getAsString();
                    mod.url = modJson.has("url") ? modJson.get("url").getAsString() : "";
                    mod.sha1 = modJson.has("sha1") ? modJson.get("sha1").getAsString() : "";
                    mod.murmur = modJson.has("murmur") ? modJson.get("murmur").getAsString() : "";
                    mod.required = !modJson.has("required") || modJson.get("required").getAsBoolean();
                    content.mods.add(mod);
                });
            }

            // Parser les fichiers de configuration
            if (json.has("configs") && json.get("configs").isJsonArray()) {
                json.getAsJsonArray("configs").forEach(element -> {
                    JsonObject configJson = element.getAsJsonObject();
                    ConfigManager.ModpackContent.ConfigFile config = new ConfigManager.ModpackContent.ConfigFile();
                    config.path = configJson.get("path").getAsString();
                    config.url = configJson.get("url").getAsString();
                    config.sha1 = configJson.has("sha1") ? configJson.get("sha1").getAsString() : "";
                    config.editable = !configJson.has("editable") || configJson.get("editable").getAsBoolean();
                    content.configs.add(config);
                });
            }

            LOGGER.info("Parsed modpack: {} (MC {})", content.modpackName, content.mcVersion);
            return content;
        } catch (Exception e) {
            LOGGER.error("Error parsing modpack content", e);
            return null;
        }
    }

    /**
     * Vérifie si une mise à jour du modpack est disponible
     */
    public static boolean isUpdateAvailable(String modpackUrl, Path modsDirectory) {
        try {
            Path metadataFile = modsDirectory.resolve("modpack_metadata.json");

            if (!Files.exists(metadataFile)) {
                LOGGER.info("No modpack metadata found, update available");
                return true;
            }

            ConfigManager.ModpackContent localContent = ConfigManager.loadConfig(
                    metadataFile,
                    ConfigManager.ModpackContent.class);

            ConfigManager.ModpackContent remoteContent = fetchModpackContent(modpackUrl);

            if (remoteContent == null) {
                return false; // Impossible de déterminer, ne pas mettre à jour
            }

            // Comparer les versions
            if (!localContent.modpackVersion.equals(remoteContent.modpackVersion)) {
                LOGGER.info("Modpack update available: {} -> {}",
                        localContent.modpackVersion,
                        remoteContent.modpackVersion);
                return true;
            }

            // Comparer le nombre de mods
            if (localContent.mods.size() != remoteContent.mods.size()) {
                LOGGER.info("Modpack has different number of mods");
                return true;
            }

            LOGGER.info("Modpack is up to date");
            return false;
        } catch (Exception e) {
            LOGGER.error("Error checking for modpack updates", e);
            return false;
        }
    }

    /**
     * Sauvegarde la configuration client
     */
    public static void saveClientConfig(Path configDir, ConfigManager.ClientConfig config) {
        try {
            Files.createDirectories(configDir);
            Path configFile = configDir.resolve("automodpack_client.json");
            ConfigManager.saveConfig(configFile, config);
        } catch (Exception e) {
            LOGGER.error("Error saving client config", e);
        }
    }

    /**
     * Charge la configuration client
     */
    public static ConfigManager.ClientConfig loadClientConfig(Path configDir) {
        try {
            Path configFile = configDir.resolve("automodpack_client.json");
            return ConfigManager.loadConfig(configFile, ConfigManager.ClientConfig.class);
        } catch (Exception e) {
            LOGGER.error("Error loading client config", e);
            return new ConfigManager.ClientConfig();
        }
    }

    /**
     * Sélectionne le modpack à utiliser
     */
    public static void selectModpack(String modpackName, String modpackUrl, Path configDir) {
        try {
            ConfigManager.ClientConfig config = loadClientConfig(configDir);
            config.selectedModpack = modpackName;

            if (config.installedModpacks == null) {
                config.installedModpacks = new HashMap<>();
            }
            config.installedModpacks.put(modpackName, modpackUrl);

            saveClientConfig(configDir, config);
            LOGGER.info("Selected modpack: {}", modpackName);
        } catch (Exception e) {
            LOGGER.error("Error selecting modpack", e);
        }
    }

    /**
     * Obtient le répertoire de mods
     */
    public static Path getModsDirectory() {
        return Paths.get(System.getProperty("user.dir"), "mods");
    }
}
