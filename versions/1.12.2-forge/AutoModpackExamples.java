// Exemples d'Utilisation - AutoModpack 1.12.2-Forge

package examples;

import pl.skidam.automodpack_loader_core_forge.config.ConfigManager;
import pl.skidam.automodpack_loader_core_forge.client.FileDownloadManager;
import pl.skidam.automodpack_loader_core_forge.client.ModpackUpdater;
import pl.skidam.automodpack_loader_core_forge.client.ModpackUtils;
import pl.skidam.automodpack_loader_core_forge.loader.LoaderManager;
import pl.skidam.automodpack_loader_core_forge.loader.ModpackLoader;
import pl.skidam.automodpack_loader_core_forge.screen.ScreenManager;
import pl.skidam.automodpack_loader_core_forge.updater.SelfUpdater;
import pl.skidam.automodpack_loader_core_forge.preload.Preload;

import java.nio.file.Paths;
import java.util.Collection;

/**
 * Exemples d'utilisation des classes AutoModpack
 */
public class AutoModpackExamples {

    // ========================================
    // Exemple 1: Accéder aux APIs Forge
    // ========================================
    public void example1_LoaderManager() {
        LoaderManager manager = new LoaderManager();
        
        // Lister tous les mods chargés
        Collection<LoaderManager.ModInfo> mods = manager.getModList();
        for (LoaderManager.ModInfo mod : mods) {
            System.out.println("Mod: " + mod.modId + 
                             " (" + mod.name + ") " + 
                             "v" + mod.version);
        }
        
        // Vérifier un mod spécifique
        boolean hasForgeMod = manager.isModLoaded("forge");
        String forgeVersion = manager.getModVersion("forge");
        System.out.println("Forge: " + (hasForgeMod ? forgeVersion : "NOT FOUND"));
        
        // Déterminer l'environnement
        String environment = manager.getEnvironmentType();
        System.out.println("Environment: " + environment); // CLIENT ou SERVER
        
        // Obtenir la version du loader
        String loaderVersion = manager.getLoaderVersion();
        System.out.println("Loader: " + loaderVersion);
    }

    // ========================================
    // Exemple 2: Télécharger des fichiers
    // ========================================
    public void example2_FileDownloadManager() {
        FileDownloadManager downloader = new FileDownloadManager();
        
        // Télécharger un fichier avec vérification SHA-1
        String url = "https://example.com/mod.jar";
        String sha1 = "abc123def456..."; // SHA-1 hash
        
        downloader.downloadFile(
            url,
            Paths.get("mods/mod.jar"),
            sha1,
            // Callback succès
            () -> System.out.println("✓ Download completed!"),
            // Callback erreur
            (error) -> System.out.println("✗ Download failed: " + error)
        );
        
        // Attendre que tous les téléchargements soient finis
        downloader.waitAll();
        System.out.println("All downloads done!");
    }

    // ========================================
    // Exemple 3: Gérer la configuration JSON
    // ========================================
    public void example3_ConfigManager() {
        ConfigManager configManager = new ConfigManager();
        
        // Charger la configuration cliente
        ConfigManager.ClientConfig clientConfig = ConfigManager.loadConfig(
            Paths.get("config/automodpack/automodpack_client.json"),
            ConfigManager.ClientConfig.class
        );
        
        if (clientConfig == null) {
            // Créer une configuration par défaut
            clientConfig = new ConfigManager.ClientConfig();
            clientConfig.enabled = true;
            clientConfig.selectedModpack = "MyPack";
            clientConfig.autoUpdate = true;
        }
        
        System.out.println("Selected modpack: " + clientConfig.selectedModpack);
        System.out.println("Auto-update: " + clientConfig.autoUpdate);
        
        // Sauvegarder les modifications
        ConfigManager.saveConfig(
            Paths.get("config/automodpack/automodpack_client.json"),
            clientConfig
        );
    }

    // ========================================
    // Exemple 4: Récupérer le contenu d'un modpack
    // ========================================
    public void example4_ModpackUtils() {
        // Récupérer le contenu modpack depuis une URL
        ConfigManager.ModpackContent content = ModpackUtils.fetchModpackContent(
            "https://example.com/modpack.json"
        );
        
        if (content != null) {
            System.out.println("Modpack: " + content.modpackName);
            System.out.println("Version: " + content.modpackVersion);
            System.out.println("Mods: " + content.mods.size());
            
            // Itérer sur les mods
            for (ConfigManager.ModFile modFile : content.mods) {
                System.out.println("  - " + modFile.name + " (" + modFile.url + ")");
                System.out.println("    SHA1: " + modFile.sha1);
                System.out.println("    Required: " + modFile.required);
            }
        } else {
            System.out.println("Failed to fetch modpack content");
        }
        
        // Vérifier s'il y a une mise à jour disponible
        boolean updateAvailable = ModpackUtils.isUpdateAvailable(
            "https://example.com/modpack.json",
            Paths.get("mods")
        );
        System.out.println("Update available: " + updateAvailable);
    }

    // ========================================
    // Exemple 5: Orchestrer les téléchargements
    // ========================================
    public void example5_ModpackUpdater() {
        // Récupérer le contenu du modpack
        ConfigManager.ModpackContent content = ModpackUtils.fetchModpackContent(
            "https://example.com/modpack.json"
        );
        
        if (content == null) {
            System.out.println("Failed to fetch modpack");
            return;
        }
        
        // Créer un updater et démarrer les téléchargements
        ModpackUpdater updater = new ModpackUpdater(content);
        updater.startUpdate(Paths.get("mods"));
        
        // Afficher la progression
        while (updater.getProgress() < 100) {
            System.out.println("Progress: " + updater.getProgress() + "%");
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
        
        // Attendre la fin
        updater.waitForDownloads();
        
        // Nettoyer les anciens mods
        updater.cleanupOldMods();
        
        // Sauvegarder les métadonnées
        updater.saveModpackMetadata(Paths.get("mods"));
        
        System.out.println("Modpack updated successfully!");
    }

    // ========================================
    // Exemple 6: Charger des mods dynamiquement
    // ========================================
    public void example6_ModpackLoader() {
        // Charger tous les mods du répertoire mods/
        ModpackLoader.loadModsFromDirectory(Paths.get("mods"));
        
        // Lister les mods chargés
        System.out.println("Loaded mods:");
        for (String modName : ModpackLoader.getLoadedMods()) {
            System.out.println("  - " + modName);
        }
        
        // Charger un mod individuel
        boolean success = ModpackLoader.loadModJar(Paths.get("mods/special-mod.jar"));
        System.out.println("Loaded special-mod.jar: " + (success ? "yes" : "no"));
        
        // Vérifier si un mod est chargé
        if (ModpackLoader.isModLoaded("special-mod.jar")) {
            System.out.println("special-mod.jar is loaded!");
        }
    }

    // ========================================
    // Exemple 7: Mettre à jour AutoModpack
    // ========================================
    public void example7_SelfUpdater() {
        // Vérifier si une nouvelle version existe
        String currentVersion = "4.0.0-beta13-for-1.12.2";
        String latestVersion = SelfUpdater.getLatestVersion();
        
        if (latestVersion != null) {
            System.out.println("Current: " + currentVersion);
            System.out.println("Latest: " + latestVersion);
            
            if (SelfUpdater.isNewer(currentVersion, latestVersion)) {
                System.out.println("Update available!");
                
                // (Note: Modrinth API n'est pas configurée dans ce exemple)
                // String downloadUrl = ...
                // SelfUpdater.downloadUpdate(downloadUrl, updatePath);
                // SelfUpdater.verifySha1(updatePath, expectedSha1);
                // SelfUpdater.installUpdate(updatePath, targetPath);
            }
        } else {
            System.out.println("Could not check for updates");
        }
    }

    // ========================================
    // Exemple 8: Afficher l'interface utilisateur
    // ========================================
    public void example8_ScreenManager() {
        // Afficher l'écran de sélection de modpack
        ScreenManager.showModpackSelectionScreen();
        
        // Afficher l'écran de progression
        ScreenManager.showDownloadProgressScreen("Downloading Modpack", 5);
        
        // Simuler la progression
        ScreenManager.DownloadProgressScreen screen = 
            ScreenManager.getCurrentDownloadScreen();
        
        if (screen != null) {
            screen.updateProgress("mod1.jar", 50);
            screen.fileCompleted("mod1.jar");
            screen.updateProgress("mod2.jar", 100);
            screen.fileCompleted("mod2.jar");
        }
        
        // Afficher succès ou erreur
        ScreenManager.showSuccessScreen("Modpack", "Installation complete!");
        ScreenManager.showErrorScreen("Modpack", "Download failed!");
        
        // Fermer les écrans
        ScreenManager.closeCurrentScreen();
    }

    // ========================================
    // Exemple 9: Initialisation complète (Preload)
    // ========================================
    public void example9_Preload() {
        // Initialiser le système complet (comme au démarrage du jeu)
        Preload.init();
        
        // Vérifier les mises à jour du mod
        Preload.checkSelfUpdates();
        
        // L'initialisation est asynchrone et gère:
        // - Chargement de la configuration
        // - Vérification des mises à jour du modpack
        // - Téléchargement des fichiers manquants
        // - Chargement des mods
        // - Sauvegarde des métadonnées
        
        // Vérifier l'état
        if (Preload.isInitialized()) {
            System.out.println("Preload initialized!");
        }
    }

    // ========================================
    // Exemple 10: Flux complet (Production)
    // ========================================
    public void example10_CompletFlow() {
        try {
            // 1. Initialiser le système
            Preload.init();
            
            // 2. Créer le manager de configuration
            ConfigManager configManager = new ConfigManager();
            
            // 3. Charger la configuration
            ConfigManager.ClientConfig config = ConfigManager.loadConfig(
                Paths.get("config/automodpack/automodpack_client.json"),
                ConfigManager.ClientConfig.class
            );
            
            if (config == null) {
                System.out.println("Creating default configuration");
                config = new ConfigManager.ClientConfig();
                config.enabled = true;
                config.autoUpdate = true;
            }
            
            // 4. Vérifier et télécharger les mises à jour
            if (config.autoUpdate && config.selectedModpack != null) {
                String modpackUrl = config.installedModpacks.get(config.selectedModpack);
                
                if (modpackUrl != null) {
                    // Récupérer le contenu du modpack
                    ConfigManager.ModpackContent content = 
                        ModpackUtils.fetchModpackContent(modpackUrl);
                    
                    if (content != null) {
                        // Créer l'updater
                        ModpackUpdater updater = new ModpackUpdater(content);
                        
                        // Afficher la progression
                        ScreenManager.showDownloadProgressScreen(
                            content.modpackName, 
                            content.mods.size()
                        );
                        
                        // Démarrer les téléchargements
                        updater.startUpdate(Paths.get("mods"));
                        updater.waitForDownloads();
                        updater.cleanupOldMods();
                        updater.saveModpackMetadata(Paths.get("mods"));
                        
                        // Succès
                        ScreenManager.showSuccessScreen("Success", 
                            "Modpack updated successfully!");
                    }
                }
            }
            
            // 5. Charger les mods
            ModpackLoader.loadModsFromDirectory(Paths.get("mods"));
            
            // 6. Afficher les mods chargés
            LoaderManager manager = new LoaderManager();
            System.out.println("Total mods loaded: " + manager.getModList().size());
            
        } catch (Exception e) {
            System.out.println("Error during initialization: " + e.getMessage());
            e.printStackTrace();
            ScreenManager.showErrorScreen("Error", 
                "Failed to initialize modpack: " + e.getMessage());
        }
    }

    // ========================================
    // Main - Tester les exemples
    // ========================================
    public static void main(String[] args) {
        AutoModpackExamples examples = new AutoModpackExamples();
        
        System.out.println("=== AutoModpack Examples ===\n");
        
        // Tester chaque exemple
        try {
            System.out.println("--- Example 1: LoaderManager ---");
            examples.example1_LoaderManager();
            System.out.println();
            
            System.out.println("--- Example 3: ConfigManager ---");
            examples.example3_ConfigManager();
            System.out.println();
            
            System.out.println("--- Example 4: ModpackUtils ---");
            examples.example4_ModpackUtils();
            System.out.println();
            
            System.out.println("--- Example 8: ScreenManager ---");
            examples.example8_ScreenManager();
            System.out.println();
            
            System.out.println("=== Examples Completed ===");
        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
