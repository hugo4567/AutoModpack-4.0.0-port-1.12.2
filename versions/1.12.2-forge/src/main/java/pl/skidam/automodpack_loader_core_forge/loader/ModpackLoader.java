package pl.skidam.automodpack_loader_core_forge.loader;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

/**
 * Gestionnaire de chargement dynamique des mods pour Forge 1.12.2
 */
public class ModpackLoader {

    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");
    private static final URLClassLoader classLoader = (URLClassLoader) ModpackLoader.class.getClassLoader();
    private static final Set<String> loadedMods = new HashSet<>();

    /**
     * Charge tous les mods du modpack - implémentation de ModpackLoaderService
     */
    public void loadModpack(List<Path> modpackMods) {
        LOGGER.info("Loading modpack with {} mods", modpackMods.size());
        
        for (Path modPath : modpackMods) {
            loadModJar(modPath);
        }
        
        LOGGER.info("Modpack loading complete. {} mods loaded", loadedMods.size());
    }

    /**
     * Charge tous les mods depuis un répertoire
     */
    public static void loadModsFromDirectory(Path modsDirectory) {
        if (!Files.exists(modsDirectory)) {
            LOGGER.warn("Mods directory does not exist: {}", modsDirectory);
            return;
        }

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(modsDirectory, "*.jar")) {
            List<Path> jarFiles = new ArrayList<>();
            for (Path file : stream) {
                jarFiles.add(file);
            }

            LOGGER.info("Found {} jar files to load", jarFiles.size());

            for (Path jarFile : jarFiles) {
                loadModJar(jarFile);
            }
        } catch (Exception e) {
            LOGGER.error("Error loading mods from directory: {}", e.getMessage());
        }
    }

    /**
     * Charge un mod JAR unique
     */
    public static boolean loadModJar(Path jarFile) {
        String modName = jarFile.getFileName().toString();

        if (loadedMods.contains(modName)) {
            LOGGER.debug("Mod already loaded: {}", modName);
            return true;
        }

        try {
            LOGGER.info("Loading mod JAR: {}", modName);

            // Ajouter le JAR au classloader
            addUrlToClassLoader(jarFile.toUri().toURL());

            loadedMods.add(modName);
            LOGGER.info("Successfully loaded mod: {}", modName);

            return true;
        } catch (Exception e) {
            LOGGER.error("Error loading mod {}: {}", modName, e.getMessage());
            return false;
        }
    }

    /**
     * Ajoute une URL au URLClassLoader
     */
    private static void addUrlToClassLoader(URL url) throws Exception {
        // Utiliser la réflexion pour accéder à la méthode protected addURL
        Method addUrlMethod = URLClassLoader.class.getDeclaredMethod("addURL", URL.class);
        addUrlMethod.setAccessible(true);
        addUrlMethod.invoke(classLoader, url);
    }

    /**
     * Décharge un mod (optionnel)
     */
    public static boolean unloadMod(String modName) {
        try {
            loadedMods.remove(modName);
            LOGGER.info("Unloaded mod: {}", modName);
            return true;
        } catch (Exception e) {
            LOGGER.error("Error unloading mod {}: {}", modName, e.getMessage());
            return false;
        }
    }

    /**
     * Retourne la liste des mods chargés
     */
    public static Set<String> getLoadedMods() {
        return Collections.unmodifiableSet(new HashSet<>(loadedMods));
    }

    /**
     * Vérifie si un mod est déjà chargé
     */
    public static boolean isModLoaded(String modName) {
        return loadedMods.contains(modName);
    }

    /**
     * Nettoie les fichiers JAR inutilisés dans le répertoire mods
     */
    public static int cleanupOldMods(Path modsDirectory, Set<String> keepMods) {
        int deleted = 0;

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(modsDirectory, "*.jar")) {
            for (Path jarFile : stream) {
                String fileName = jarFile.getFileName().toString();

                // Ne pas supprimer les mods à conserver
                if (keepMods.stream().anyMatch(keep -> fileName.contains(keep))) {
                    continue;
                }

                try {
                    Files.delete(jarFile);
                    deleted++;
                    LOGGER.info("Deleted old mod file: {}", fileName);
                } catch (Exception e) {
                    LOGGER.warn("Could not delete {}: {}", fileName, e.getMessage());
                }
            }
        } catch (Exception e) {
            LOGGER.error("Error cleaning up old mods: {}", e.getMessage());
        }

        return deleted;
    }

    /**
     * Valide qu'un fichier JAR est un mod valide
     */
    public static boolean isValidModJar(Path jarFile) {
        try {
            // Vérifier que c'est un ZIP valide
            java.util.jar.JarFile jar = new java.util.jar.JarFile(jarFile.toFile());

            // Vérifier la présence d'un manifest
            java.util.jar.Manifest manifest = jar.getManifest();
            jar.close();

            return manifest != null;
        } catch (Exception e) {
            LOGGER.debug("Invalid JAR file {}: {}", jarFile, e.getMessage());
            return false;
        }
    }
}
