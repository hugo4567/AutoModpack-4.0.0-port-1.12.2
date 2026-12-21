package pl.skidam.automodpack_loader_core_forge.screen;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;

/**
 * Écran de succès pour Forge 1.12.2
 * Utilise l'API GuiScreen native de Forge
 */
public class SuccessScreen extends GuiScreen {

    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");
    
    private final String title;
    private final String message;
    private GuiButton okButton;
    private long displayStartTime = System.currentTimeMillis();
    private static final long AUTO_CLOSE_DELAY = 5000; // 5 secondes

    public SuccessScreen(String title, String message) {
        this.title = title;
        this.message = message;
        LOGGER.info("SuccessScreen: {} - {}", title, message);
    }

    @Override
    public void initGui() {
        buttonList.clear();
        
        int centerX = width / 2;
        okButton = new GuiButton(0, centerX - 100, height / 2 + 80, 200, 20, "OK");
        buttonList.add(okButton);
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        
        // Auto-fermer après le délai
        if (System.currentTimeMillis() - displayStartTime > AUTO_CLOSE_DELAY) {
            mc.displayGuiScreen(null);
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 0) { // OK
            mc.displayGuiScreen(null);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        
        // Fond semi-transparent vert pour le succès
        drawRect(width / 2 - 200, height / 2 - 120, width / 2 + 200, height / 2 + 130, 0xCC000000);
        drawRect(width / 2 - 200, height / 2 - 120, width / 2 + 200, height / 2 - 118, 0xFF00FF00);
        drawRect(width / 2 - 200, height / 2 + 128, width / 2 + 200, height / 2 + 130, 0xFF00FF00);
        drawRect(width / 2 - 200, height / 2 - 120, width / 2 - 198, height / 2 + 130, 0xFF00FF00);
        drawRect(width / 2 + 198, height / 2 - 120, width / 2 + 200, height / 2 + 130, 0xFF00FF00);
        
        // Icône de succès
        drawCenteredString(fontRenderer, "✓", width / 2, height / 2 - 100, 0xFF00FF00);
        
        // Titre
        drawCenteredString(fontRenderer, title, width / 2, height / 2 - 70, 0xFFFFFFFF);
        
        // Message
        drawCenteredString(fontRenderer, message, width / 2, height / 2 - 40, 0xFFCCFFCC);
        
        // Compte à rebours
        long remaining = (AUTO_CLOSE_DELAY - (System.currentTimeMillis() - displayStartTime)) / 1000;
        if (remaining > 0) {
            drawCenteredString(fontRenderer, "Fermeture automatique dans " + remaining + "s...", 
                width / 2, height / 2 + 10, 0xFF888888);
        }
        
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}