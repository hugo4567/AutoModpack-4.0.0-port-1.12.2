package pl.skidam.automodpack_loader_core_forge.screen;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;

/**
 * Écran d'erreur pour Forge 1.12.2
 * Utilise l'API GuiScreen native de Forge
 */
public class ErrorScreen extends GuiScreen {

    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");
    
    private final String title;
    private final String message;
    private GuiButton okButton;
    private GuiButton detailsButton;
    private String details = "";
    private boolean showDetails = false;

    public ErrorScreen(String title, String message) {
        this.title = title;
        this.message = message;
        LOGGER.error("ErrorScreen: {} - {}", title, message);
    }

    public ErrorScreen(String title, String message, String details) {
        this.title = title;
        this.message = message;
        this.details = details;
        LOGGER.error("ErrorScreen: {} - {} ({})", title, message, details);
    }

    @Override
    public void initGui() {
        buttonList.clear();
        
        int centerX = width / 2;
        okButton = new GuiButton(0, centerX - 100, height / 2 + 80, 200, 20, "OK");
        buttonList.add(okButton);
        
        if (!details.isEmpty()) {
            detailsButton = new GuiButton(1, centerX - 100, height / 2 + 105, 200, 20, showDetails ? "Masquer détails" : "Afficher détails");
            buttonList.add(detailsButton);
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 0) { // OK
            mc.displayGuiScreen(null);
        } else if (button.id == 1) { // Détails
            showDetails = !showDetails;
            detailsButton.displayString = showDetails ? "Masquer détails" : "Afficher détails";
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        
        // Fond semi-transparent rouge pour l'erreur
        drawRect(width / 2 - 200, height / 2 - 120, width / 2 + 200, height / 2 + 130, 0xCC000000);
        drawRect(width / 2 - 200, height / 2 - 120, width / 2 + 200, height / 2 - 118, 0xFFFF0000);
        drawRect(width / 2 - 200, height / 2 + 128, width / 2 + 200, height / 2 + 130, 0xFFFF0000);
        drawRect(width / 2 - 200, height / 2 - 120, width / 2 - 198, height / 2 + 130, 0xFFFF0000);
        drawRect(width / 2 + 198, height / 2 - 120, width / 2 + 200, height / 2 + 130, 0xFFFF0000);
        
        // Icône d'erreur
        drawCenteredString(fontRenderer, "✗", width / 2, height / 2 - 100, 0xFFFF0000);
        
        // Titre
        drawCenteredString(fontRenderer, title, width / 2, height / 2 - 70, 0xFFFFFFFF);
        
        // Message
        drawCenteredString(fontRenderer, message, width / 2, height / 2 - 40, 0xFFCCCCCC);
        
        // Détails
        if (showDetails && !details.isEmpty()) {
            drawCenteredString(fontRenderer, "Détails:", width / 2, height / 2 - 10, 0xFF888888);
            // Tronquer si trop long
            String displayDetails = details.length() > 80 ? details.substring(0, 77) + "..." : details;
            drawCenteredString(fontRenderer, displayDetails, width / 2, height / 2 + 10, 0xFF888888);
        }
        
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}