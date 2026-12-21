package pl.skidam.automodpack_loader_core_forge.loader;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import pl.skidam.automodpack_loader_core_forge.ForgeSide;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Implémentation de LoaderService pour Forge 1.12.2
 * Accès aux informations du loader Forge 1.12.2
 */
public class LoaderManager {
    
    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");
    private Collection<ModInfo> modList = null;

    public LoaderManager() {
        LOGGER.info("LoaderManager initialized for Forge 1.12.2");
    }

    public String getPlatformType() {
        return "forge";
    }

    /**
     * Récupère la liste de tous les mods chargés
     */
    public Collection<ModInfo> getModList() {
        if (modList != null) {
            return modList;
        }
        
        modList = new ArrayList<>();
        
        try {
            List<ModContainer> activeModList = Loader.instance().getActiveModList();
            
            for (ModContainer container : activeModList) {
                ModInfo mod = new ModInfo(
                    container.getModId(),
                    container.getName(),
                    container.getVersion(),
                    container.getSource() != null ? container.getSource().toPath() : null
                );
                modList.add(mod);
            }
            
            LOGGER.info("Loaded {} mods", modList.size());
        } catch (Exception e) {
            LOGGER.error("Error getting mod list", e);
        }
        
        return modList;
    }

    /**
     * Obtient la version d'un mod spécifique
     */
    public String getModVersion(String modId) {
        try {
            ModContainer container = Loader.instance().getIndexedModList().get(modId);
            if (container != null) {
                return container.getVersion();
            }
        } catch (Exception e) {
            LOGGER.error("Error getting mod version for {}", modId, e);
        }
        return "unknown";
    }

    /**
     * Vérifie si un mod est chargé
     */
    public boolean isModLoaded(String modId) {
        try {
            return Loader.instance().getIndexedModList().containsKey(modId);
        } catch (Exception e) {
            LOGGER.error("Error checking if mod {} is loaded", modId, e);
            return false;
        }
    }

    /**
     * Obtient le chemin d'un mod
     */
    public Path getModPath(String modId) {
        try {
            ModContainer container = Loader.instance().getIndexedModList().get(modId);
            if (container != null && container.getSource() != null) {
                return container.getSource().toPath();
            }
        } catch (Exception e) {
            LOGGER.error("Error getting mod path for {}", modId, e);
        }
        return null;
    }

    /**
     * Récupère le type d'environnement (CLIENT ou SERVER)
     */
    public String getEnvironmentType() {
        try {
            return ForgeSide.getSide().name();
        } catch (Exception e) {
            LOGGER.debug("Could not determine environment type: {}", e.getMessage());
        }

        return "UNKNOWN";
    }

    /**
     * Obtient la version du loader Forge
     */
    public String getLoaderVersion() {
        try {
            return Loader.instance().getFMLVersionString();
        } catch (Exception e) {
            LOGGER.error("Error getting loader version", e);
            return "unknown";
        }
    }

    /**
     * Classe interne pour stocker les infos d'un mod
     */
    public static class ModInfo {
        public final String modId;
        public final String name;
        public final String version;
        public final Path path;

        public ModInfo(String modId, String name, String version, Path path) {
            this.modId = modId;
            this.name = name;
            this.version = version;
            this.path = path;
        }

        @Override
        public String toString() {
            return modId + " v" + version;
        }
    }
}
