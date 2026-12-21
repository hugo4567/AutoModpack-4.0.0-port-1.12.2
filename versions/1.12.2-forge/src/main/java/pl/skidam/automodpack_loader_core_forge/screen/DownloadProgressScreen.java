package pl.skidam.automodpack_loader_core_forge.screen;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;

/**
 * Écran de progression de téléchargement pour Forge 1.12.2
 * Utilise l'API GuiScreen native de Forge
 */
public class DownloadProgressScreen extends GuiScreen {

    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");
    
    private final String title;
    private final int totalFiles;
    private int completedFiles = 0;
    private int failedFiles = 0;
    private String currentFile = "";
    private long bytesDownloaded = 0;
    private long totalBytes = 0;
    private String statusMessage = "Initialisation...";
    private GuiButton cancelButton;
    private boolean cancelled = false;
    private long startTime = System.currentTimeMillis();

    public DownloadProgressScreen(String title, int totalFiles) {
        this.title = title;
        this.totalFiles = totalFiles;
        LOGGER.info("Created DownloadProgressScreen: {} ({} files)", title, totalFiles);
    }

    @Override
    public void initGui() {
        buttonList.clear();
        
        int centerX = width / 2;
        cancelButton = new GuiButton(0, centerX - 100, height / 2 + 100, 200, 20, "Annuler");
        buttonList.add(cancelButton);
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 0) { // Annuler
            cancelled = true;
            LOGGER.info("Download cancelled by user");
            mc.displayGuiScreen(new ErrorScreen("Téléchargement annulé", "Le téléchargement a été annulé par l'utilisateur"));
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        
        // Titre
        drawCenteredString(fontRenderer, title, width / 2, 40, 0xFFFFFF);
        
        // Barre de progression principale
        int barX = width / 2 - 150;
        int barY = height / 2 - 50;
        int barWidth = 300;
        int barHeight = 20;
        
        // Fond de la barre
        drawRect(barX, barY, barX + barWidth, barY + barHeight, 0xFF333333);
        drawRect(barX, barY, barX + barWidth, barY + barHeight, 0xFF000000);
        
        // Progression
        int progress = getProgress();
        int progressWidth = (int) (barWidth * progress / 100.0f);
        if (progressWidth > 0) {
            // Couleur selon l'état
            int progressColor = failedFiles > 0 ? 0xFFCC0000 : 0xFF00AA00;
            drawRect(barX, barY, barX + progressWidth, barY + barHeight, progressColor);
        }
        
        // Bordure
        drawRect(barX - 1, barY - 1, barX + barWidth + 1, barY, 0xFFFFFFFF);
        drawRect(barX - 1, barY + barHeight, barX + barWidth + 1, barY + barHeight + 1, 0xFFFFFFFF);
        drawRect(barX - 1, barY - 1, barX, barY + barHeight + 1, 0xFFFFFFFF);
        drawRect(barX + barWidth, barY - 1, barX + barWidth + 1, barY + barHeight + 1, 0xFFFFFFFF);
        
        // Texte de progression
        String progressText = String.format("%d%% (%d/%d fichiers)", progress, completedFiles + failedFiles, totalFiles);
        drawCenteredString(fontRenderer, progressText, width / 2, barY - 15, 0xFFFFFF);
        
        // Fichier actuel
        if (!currentFile.isEmpty()) {
            drawCenteredString(fontRenderer, "Fichier: " + currentFile, width / 2, barY + 30, 0xAAAAAA);
        }
        
        // Vitesse et temps
        long elapsed = System.currentTimeMillis() - startTime;
        if (elapsed > 0 && bytesDownloaded > 0) {
            double speedMBps = (bytesDownloaded / 1024.0 / 1024.0) / (elapsed / 1000.0);
            String speedText = String.format("Vitesse: %.2f MB/s", speedMBps);
            drawCenteredString(fontRenderer, speedText, width / 2, barY + 50, 0x888888);
            
            if (totalBytes > 0 && bytesDownloaded < totalBytes) {
                long remainingBytes = totalBytes - bytesDownloaded;
                double etaSeconds = remainingBytes / (bytesDownloaded / (elapsed / 1000.0));
                String etaText = String.format("Temps restant: %s", formatTime((long) etaSeconds));
                drawCenteredString(fontRenderer, etaText, width / 2, barY + 65, 0x888888);
            }
        }
        
        // Message de statut
        drawCenteredString(fontRenderer, statusMessage, width / 2, height / 2 + 70, 0xFFFF00);
        
        // Statistiques
        String statsText = String.format("Réussis: %d | Échoués: %d | Total: %d", completedFiles, failedFiles, totalFiles);
        drawCenteredString(fontRenderer, statsText, width / 2, height / 2 + 130, 0x888888);
        
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    public void updateProgress(String fileName, int progress) {
        this.currentFile = fileName;
        this.statusMessage = "Téléchargement: " + fileName + " (" + progress + "%)";
    }

    public void fileCompleted(String fileName) {
        this.completedFiles++;
        this.bytesDownloaded += estimateFileSize(fileName);
        this.statusMessage = "Terminé: " + fileName;
        LOGGER.info("File downloaded: {} ({}/{})", fileName, completedFiles, totalFiles);
    }

    public void fileFailed(String fileName, String reason) {
        this.failedFiles++;
        this.statusMessage = "Échec: " + fileName + " - " + reason;
        LOGGER.warn("File failed: {} - {} ({}/{})", fileName, reason, completedFiles + failedFiles, totalFiles);
    }

    public void setTotalBytes(long totalBytes) {
        this.totalBytes = totalBytes;
    }

    public void addBytesDownloaded(long bytes) {
        this.bytesDownloaded += bytes;
    }

    public int getProgress() {
        if (totalFiles == 0) return 0;
        return ((completedFiles + failedFiles) * 100) / totalFiles;
    }

    public boolean isComplete() {
        return (completedFiles + failedFiles) >= totalFiles;
    }

    public boolean isCancelled() {
        return cancelled;
    }

    private long estimateFileSize(String fileName) {
        // Estimation approximative basée sur l'extension
        if (fileName.endsWith(".jar")) return 5 * 1024 * 1024; // 5MB pour les mods
        if (fileName.endsWith(".json") || fileName.endsWith(".cfg")) return 10 * 1024; // 10KB pour les configs
        return 1024 * 1024; // 1MB par défaut
    }

    private String formatTime(long seconds) {
        if (seconds < 60) return seconds + "s";
        if (seconds < 3600) return (seconds / 60) + "m " + (seconds % 60) + "s";
        return (seconds / 3600) + "h " + ((seconds % 3600) / 60) + "m";
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}