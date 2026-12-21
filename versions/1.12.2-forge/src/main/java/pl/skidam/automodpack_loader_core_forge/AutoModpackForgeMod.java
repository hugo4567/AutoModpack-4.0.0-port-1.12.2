package pl.skidam.automodpack_loader_core_forge;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import pl.skidam.automodpack_loader_core_forge.config.ConfigManager;
import pl.skidam.automodpack_loader_core_forge.loader.LoaderManager;
import pl.skidam.automodpack_loader_core_forge.loader.ModpackLoader;
import pl.skidam.automodpack_loader_core_forge.preload.Preload;
import pl.skidam.automodpack_loader_core_forge.server.HandshakeSyncManager;
import pl.skidam.automodpack_loader_core_forge.server.ServerModpackConfig;
import pl.skidam.automodpack_loader_core_forge.server.ServerModpackHttpServer;
import pl.skidam.automodpack_loader_core_forge.server.ServerModpackSelector;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/**
 * Classe principale du mod AutoModpack pour Forge 1.12.2
 */
@Mod(
    modid = AutoModpackForgeMod.MODID,
    name = AutoModpackForgeMod.NAME,
    version = AutoModpackForgeMod.VERSION,
    acceptedMinecraftVersions = "[1.12.2]",
    useMetadata = true
)
public class AutoModpackForgeMod {

    public static final String MODID = "automodpack";
    public static final String NAME = "AutoModpack";
    public static final String VERSION = "4.0.0-beta13-for-1.12.2";

    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");
    private static LoaderManager loaderManager;
    private static ModpackLoader modpackLoader;
    private static Map<String, ServerModpackContent> serverModpacks = new HashMap<>();
    private static ServerModpackHttpServer serverModpackHttpServer;
    private Path gameDirectory;

    @SidedProxy(
        clientSide = "pl.skidam.automodpack_loader_core_forge.ClientProxy",
        serverSide = "pl.skidam.automodpack_loader_core_forge.CommonProxy"
    )
    public static CommonProxy proxy;

    @Mod.Instance(MODID)
    public static AutoModpackForgeMod instance;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        LOGGER.info("========================================");
        LOGGER.info("AutoModpack Forge 1.12.2 pre-initialization");
        LOGGER.info("Version: " + VERSION);
        LOGGER.info("========================================");
        
        try {
            gameDirectory = event.getModConfigurationDirectory().toPath().getParent();
            loaderManager = new LoaderManager();
            modpackLoader = new ModpackLoader();
            LOGGER.info("LoaderManager initialized successfully");
            LOGGER.info("Platform type: " + loaderManager.getPlatformType());
            LOGGER.info("Game directory: " + gameDirectory.toAbsolutePath());
            
            if (ForgeSide.isClient()) {
                Preload.init();
                LOGGER.info("Preload system initialized");

                // Charger les mods du modpack après le préchargement
                loadModpackMods();
            } else {
                LOGGER.info("Skipping client modpack preload on dedicated server");
            }
        } catch (Exception e) {
            LOGGER.error("Failed to initialize AutoModpack", e);
            if (ForgeSide.isClient()) {
                proxy.showErrorScreen("AutoModpack", "Initialization failed: " + e.getMessage());
            }
        }
    }
    
    /**
     * Charge les mods du modpack après l'initialisation
     */
    private void loadModpackMods() {
        try {
            java.nio.file.Path modsDir = java.nio.file.Paths.get("mods");
            if (java.nio.file.Files.exists(modsDir)) {
                LOGGER.info("Loading modpack mods from: {}", modsDir.toAbsolutePath());
                ModpackLoader.loadModsFromDirectory(modsDir);
            }
        } catch (Exception e) {
            LOGGER.error("Error loading modpack mods", e);
        }
    }
    
    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        LOGGER.info("AutoModpack Forge 1.12.2 initialization phase");
        
        try {
            proxy.registerConnectionListener();
            if (loaderManager != null) {
                LOGGER.info("Loader manager is ready");
                LOGGER.info("Mods found: " + loaderManager.getModList().size());
                
            }
        } catch (Exception e) {
            LOGGER.error("Error during initialization", e);
        }
    }
    
    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        LOGGER.info("AutoModpack Forge 1.12.2 post-initialization");
        
        try {
            // Vérifier les mises à jour du mod lui-même
            if (ForgeSide.isClient() && !Thread.currentThread().isDaemon()) {
                new Thread(() -> Preload.checkSelfUpdates(), "AutoModpack-SelfUpdate").start();
            }
        } catch (Exception e) {
            LOGGER.warn("Error checking self-updates", e);
        }
    }
    
    @Mod.EventHandler
    public void loadComplete(FMLLoadCompleteEvent event) {
        LOGGER.info("========================================");
        LOGGER.info("AutoModpack Forge 1.12.2 loaded successfully!");
        LOGGER.info("Environment: " + loaderManager.getEnvironmentType());
        LOGGER.info("Loader version: " + loaderManager.getLoaderVersion());
        LOGGER.info("========================================");
        
        if (ForgeSide.isClient()) {
            proxy.showSuccessScreen("AutoModpack", "Modpack loaded successfully!");
        }
    }
    
    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        LOGGER.info("Server starting with AutoModpack");
        LOGGER.info("Server mods: " + loaderManager.getModList().size());
        
        // Générer le contenu du modpack côté serveur
        generateServerModpackContent();

        if (!ForgeSide.isClient()) {
            Path serverModsDirectory = gameDirectory.resolve("mods");
            try {
                ServerModpackConfig config = ServerModpackConfig.load(
                        gameDirectory.resolve("config/automodpack/server-modpack.json"));
                Set<String> selectedMods = ServerModpackSelector.selectForgeRequiredMods(serverModsDirectory, config);
                LOGGER.info("AutoModpack selected {} server mod JAR(s) for client synchronization", selectedMods.size());
                startServerModpackHttpServer(readServerPort(gameDirectory), serverModsDirectory, selectedMods);
                if (serverModpackHttpServer != null) {
                    HandshakeSyncManager.getInstance().attach(serverModpackHttpServer);
                }
            } catch (IOException e) {
                LOGGER.error("Could not safely select server mod JARs; AutoModpack file service will not start", e);
            }
        }
    }

    static int readServerPort(Path gameDirectory) {
        Properties properties = new Properties();
        Path serverProperties = gameDirectory.resolve("server.properties");
        if (Files.isRegularFile(serverProperties)) {
            try (InputStream input = Files.newInputStream(serverProperties)) {
                properties.load(input);
            } catch (IOException e) {
                LOGGER.warn("Could not read server.properties; using default Minecraft port", e);
            }
        }

        String configuredPort = properties.getProperty("server-port", "25565").trim();
        try {
            int port = Integer.parseInt(configuredPort);
            if (port < 1 || port > 65535) {
                throw new NumberFormatException("Port is out of range");
            }
            return port;
        } catch (NumberFormatException e) {
            LOGGER.warn("Invalid server-port '{}'; using default Minecraft port 25565", configuredPort);
            return 25565;
        }
    }

    private void startServerModpackHttpServer(int minecraftPort, Path modsDirectory, Set<String> selectedMods) {
        if (minecraftPort < 0 || minecraftPort >= 65535) {
            LOGGER.warn("Cannot start AutoModpack file service for invalid Minecraft port {}", minecraftPort);
            return;
        }

        try {
            serverModpackHttpServer = new ServerModpackHttpServer(
                    modsDirectory, ServerModpackHttpServer.DEFAULT_MODPACK_NAME, selectedMods);
            serverModpackHttpServer.start(minecraftPort + 1);
        } catch (IOException e) {
            LOGGER.error("Could not start AutoModpack file service on port {}", minecraftPort + 1, e);
            serverModpackHttpServer = null;
        }
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        if (serverModpackHttpServer != null) {
            serverModpackHttpServer.stop();
            serverModpackHttpServer = null;
        }
    }

    /**
     * Génère le contenu du modpack pour le serveur (similaire à core Server.java)
     */
    private void generateServerModpackContent() {
        try {
            LOGGER.info("Generating server modpack content...");
            
            Path cwd = Paths.get(System.getProperty("user.dir"));
            Path modpackDir = cwd.resolve("automodpack").resolve("modpacks");
            
            if (!Files.exists(modpackDir)) {
                Files.createDirectories(modpackDir);
                LOGGER.info("Created modpack directory: {}", modpackDir);
            }
            
            // Scanner les modpacks installés
            try (java.nio.file.DirectoryStream<Path> stream = Files.newDirectoryStream(modpackDir)) {
                for (Path entry : stream) {
                    if (Files.isDirectory(entry)) {
                        String modpackName = entry.getFileName().toString();
                        ServerModpackContent content = new ServerModpackContent(modpackName, entry, cwd);
                        content.generate();
                        serverModpacks.put(modpackName, content);
                        LOGGER.info("Generated server modpack content for: {}", modpackName);
                    }
                }
            }
            
            LOGGER.info("Server modpack content generation complete. {} modpacks processed.", serverModpacks.size());
        } catch (Exception e) {
            LOGGER.error("Error generating server modpack content", e);
        }
    }
    
    /**
     * Obtient l'instance du gestionnaire de chargeur.
     * @return Le gestionnaire de chargeur
     */
    public static LoaderManager getLoaderManager() {
        return loaderManager;
    }
    
    /**
     * Obtient le chargeur de modpack.
     * @return Le chargeur de modpack
     */
    public static ModpackLoader getModpackLoader() {
        return modpackLoader;
    }
    
    /**
     * Contenu du modpack côté serveur
     */
    public static class ServerModpackContent {
        private final String modpackName;
        private final Path modpackPath;
        private final Path cwd;
        
        public ServerModpackContent(String modpackName, Path modpackPath, Path cwd) {
            this.modpackName = modpackName;
            this.modpackPath = modpackPath;
            this.cwd = cwd;
        }
        
        public void generate() throws IOException {
            Path contentFile = modpackPath.resolve("modpack-content.json");
            
            // Créer la structure du contenu
            ConfigManager.ServerModpackContent content = new ConfigManager.ServerModpackContent();
            content.modpackName = modpackName;
            content.list = new java.util.ArrayList<>();
            
            // Scanner les fichiers du modpack
            scanDirectory(modpackPath, modpackPath, content.list);
            
            // Sauvegarder le fichier de contenu
            String json = new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(content);
            Files.write(contentFile, json.getBytes("UTF-8"));
            
            LOGGER.info("Generated modpack content: {} ({} files)", contentFile, content.list.size());
        }
        
        private void scanDirectory(Path root, Path current, java.util.List<ConfigManager.ServerModpackFile> list) throws IOException {
            try (java.nio.file.DirectoryStream<Path> stream = Files.newDirectoryStream(current)) {
                for (Path entry : stream) {
                    Path relative = root.relativize(entry);
                    String relativePath = relative.toString().replace('\\', '/');
                    
                    if (Files.isDirectory(entry)) {
                        scanDirectory(root, entry, list);
                    } else {
                        ConfigManager.ServerModpackFile file = new ConfigManager.ServerModpackFile();
                        file.file = relativePath;
                        file.sha1 = calculateSHA1(entry);
                        file.size = String.valueOf(Files.size(entry));
                        file.type = "file";
                        file.editable = isEditableFile(relativePath);
                        list.add(file);
                    }
                }
            }
        }
        
        private String calculateSHA1(Path file) {
            try {
                java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-1");
                byte[] bytes = Files.readAllBytes(file);
                byte[] hash = digest.digest(bytes);
                StringBuilder sb = new StringBuilder();
                for (byte b : hash) {
                    sb.append(String.format("%02x", b));
                }
                return sb.toString();
            } catch (Exception e) {
                LOGGER.warn("Failed to calculate SHA-1 for {}", file, e);
                return "";
            }
        }
        
        private boolean isEditableFile(String path) {
            String lower = path.toLowerCase();
            return lower.endsWith(".cfg") || lower.endsWith(".json") || lower.endsWith(".txt") 
                || lower.endsWith(".properties") || lower.endsWith(".toml");
        }
    }
}
