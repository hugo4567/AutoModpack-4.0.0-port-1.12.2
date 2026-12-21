package pl.skidam.automodpack_loader_core_forge.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Gestionnaire des écrans et interfaces utilisateur pour Forge 1.12.2
 * Utilise l'API GuiScreen native de Forge
 */
public class ScreenManager {

    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");

    /**
     * Affiche l'écran de sélection de modpack
     */
    public static void showModpackSelectionScreen() {
        try {
            LOGGER.info("Showing modpack selection screen");
            Minecraft.getMinecraft().displayGuiScreen(new ModpackSelectionScreen());
        } catch (Exception e) {
            LOGGER.error("Error showing modpack selection screen: {}", e.getMessage(), e);
        }
    }

    /**
     * Affiche l'écran de progression de téléchargement
     */
    public static void showDownloadProgressScreen(String title, int totalFiles) {
        try {
            LOGGER.info("Showing download progress screen: {} ({} files)", title, totalFiles);
            Minecraft.getMinecraft().displayGuiScreen(new DownloadProgressScreen(title, totalFiles));
        } catch (Exception e) {
            LOGGER.error("Error showing download progress screen: {}", e.getMessage(), e);
        }
    }

    /**
     * Ferme l'écran actuel
     */
    public static void closeCurrentScreen() {
        LOGGER.info("Closing current screen");
        Minecraft.getMinecraft().displayGuiScreen(null);
    }

    /**
     * Affiche un message d'erreur
     */
    public static void showErrorScreen(String title, String message) {
        try {
            LOGGER.error("Showing error screen: {} - {}", title, message);
            Minecraft.getMinecraft().displayGuiScreen(new ErrorScreen(title, message));
        } catch (Exception e) {
            LOGGER.error("Error showing error screen: {}", e.getMessage(), e);
        }
    }

    /**
     * Affiche un message d'erreur avec détails
     */
    public static void showErrorScreen(String title, String message, String details) {
        try {
            LOGGER.error("Showing error screen: {} - {} ({})", title, message, details);
            Minecraft.getMinecraft().displayGuiScreen(new ErrorScreen(title, message, details));
        } catch (Exception e) {
            LOGGER.error("Error showing error screen: {}", e.getMessage(), e);
        }
    }

    /**
     * Affiche un message de succès
     */
    public static void showSuccessScreen(String title, String message) {
        try {
            LOGGER.info("Showing success screen: {} - {}", title, message);
            Minecraft.getMinecraft().displayGuiScreen(new SuccessScreen(title, message));
        } catch (Exception e) {
            LOGGER.error("Error showing success screen: {}", e.getMessage(), e);
        }
    }
}
