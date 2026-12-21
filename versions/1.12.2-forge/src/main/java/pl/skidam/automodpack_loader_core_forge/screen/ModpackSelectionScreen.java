package pl.skidam.automodpack_loader_core_forge.screen;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Écran de sélection de modpack pour Forge 1.12.2
 * Utilise l'API GuiScreen native de Forge
 */
public class ModpackSelectionScreen extends GuiScreen {

    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");
    
    private final List<ModpackOption> modpacks = new ArrayList<>();
    private int selectedIndex = -1;
    private GuiButton selectButton;
    private GuiButton refreshButton;
    private GuiButton cancelButton;
    private int scrollOffset = 0;
    private static final int ITEM_HEIGHT = 40;
    private static final int MAX_VISIBLE_ITEMS = 8;

    public ModpackSelectionScreen() {
        LOGGER.info("Created ModpackSelectionScreen");
    }

    @Override
    public void initGui() {
        buttonList.clear();
        
        int centerX = width / 2;
        int startY = height / 2 - 100;
        
        selectButton = new GuiButton(0, centerX - 100, startY + 200, 200, 20, "Sélectionner");
        refreshButton = new GuiButton(1, centerX - 100, startY + 225, 95, 20, "Actualiser");
        cancelButton = new GuiButton(2, centerX + 5, startY + 225, 95, 20, "Annuler");
        
        buttonList.add(selectButton);
        buttonList.add(refreshButton);
        buttonList.add(cancelButton);
        
        updateButtonStates();
        
        // Charger les modpacks disponibles
        loadAvailableModpacks();
    }

    private void loadAvailableModpacks() {
        modpacks.clear();
        
        try {
            java.nio.file.Path modpacksDir = java.nio.file.Paths.get("automodpack", "modpacks");
            if (java.nio.file.Files.exists(modpacksDir)) {
                try (java.nio.file.DirectoryStream<java.nio.file.Path> stream = 
                        java.nio.file.Files.newDirectoryStream(modpacksDir, "*.json")) {
                    for (java.nio.file.Path file : stream) {
                        try {
                            String content = new String(java.nio.file.Files.readAllBytes(file));
                            // Parser simple pour extraire le nom et la version
                            String name = extractJsonValue(content, "modpackName");
                            String version = extractJsonValue(content, "modpackVersion");
                            String description = extractJsonValue(content, "description");
                            
                            if (name != null && !name.isEmpty()) {
                                modpacks.add(new ModpackOption(name, version != null ? version : "1.0.0", 
                                    description != null ? description : "Aucune description"));
                            }
                        } catch (Exception e) {
                            LOGGER.warn("Failed to parse modpack file: {}", file, e);
                        }
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.error("Error loading modpacks", e);
        }
        
        LOGGER.info("Loaded {} modpacks", modpacks.size());
    }

    private String extractJsonValue(String json, String key) {
        String searchKey = "\"" + key + "\"";
        int keyIndex = json.indexOf(searchKey);
        if (keyIndex == -1) return null;
        
        int colonIndex = json.indexOf(":", keyIndex);
        if (colonIndex == -1) return null;
        
        int valueStart = json.indexOf("\"", colonIndex);
        if (valueStart == -1) return null;
        
        int valueEnd = json.indexOf("\"", valueStart + 1);
        if (valueEnd == -1) return null;
        
        return json.substring(valueStart + 1, valueEnd);
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        switch (button.id) {
            case 0: // Sélectionner
                if (selectedIndex >= 0 && selectedIndex < modpacks.size()) {
                    ModpackOption selected = modpacks.get(selectedIndex);
                    LOGGER.info("Selected modpack: {} v{}", selected.name, selected.version);
                    // TODO: Lancer le téléchargement du modpack sélectionné
                    mc.displayGuiScreen(new DownloadProgressScreen("Téléchargement: " + selected.name, 0));
                }
                break;
            case 1: // Actualiser
                loadAvailableModpacks();
                selectedIndex = -1;
                updateButtonStates();
                break;
            case 2: // Annuler
                mc.displayGuiScreen(null);
                break;
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        
        // Titre
        drawCenteredString(fontRenderer, "AutoModpack - Sélection du Modpack", width / 2, 20, 0xFFFFFF);
        drawCenteredString(fontRenderer, "Choisissez un modpack à charger", width / 2, 40, 0xAAAAAA);
        
        // Liste des modpacks
        int startY = 60;
        int listWidth = 400;
        int listX = (width - listWidth) / 2;
        
        // Fond de la liste
        drawRect(listX - 5, startY - 5, listX + listWidth + 5, startY + MAX_VISIBLE_ITEMS * ITEM_HEIGHT + 5, 0x80000000);
        
        for (int i = 0; i < Math.min(modpacks.size(), MAX_VISIBLE_ITEMS); i++) {
            int index = i + scrollOffset;
            if (index >= modpacks.size()) break;
            
            ModpackOption modpack = modpacks.get(index);
            int itemY = startY + i * ITEM_HEIGHT;
            boolean isSelected = (index == selectedIndex);
            boolean isHovered = mouseX >= listX && mouseX <= listX + listWidth && 
                               mouseY >= itemY && mouseY <= itemY + ITEM_HEIGHT;
            
            // Fond de l'item
            int bgColor = isSelected ? 0x800080FF : (isHovered ? 0x80404040 : 0x80202020);
            drawRect(listX, itemY, listX + listWidth, itemY + ITEM_HEIGHT, bgColor);
            
            // Bordure si sélectionné
            if (isSelected) {
                drawRect(listX, itemY, listX + listWidth, itemY + 1, 0xFF0080FF);
                drawRect(listX, itemY + ITEM_HEIGHT - 1, listX + listWidth, itemY + ITEM_HEIGHT, 0xFF0080FF);
                drawRect(listX, itemY, listX + 1, itemY + ITEM_HEIGHT, 0xFF0080FF);
                drawRect(listX + listWidth - 1, itemY, listX + listWidth, itemY + ITEM_HEIGHT, 0xFF0080FF);
            }
            
            // Texte
            drawString(fontRenderer, modpack.name, listX + 10, itemY + 5, 0xFFFFFF);
            drawString(fontRenderer, "v" + modpack.version, listX + 10, itemY + 20, 0xAAAAAA);
            drawString(fontRenderer, modpack.description, listX + 200, itemY + 5, 0x888888);
        }
        
        // Indicateur de défilement
        if (modpacks.size() > MAX_VISIBLE_ITEMS) {
            drawCenteredString(fontRenderer, "... et " + (modpacks.size() - MAX_VISIBLE_ITEMS) + " de plus", 
                width / 2, startY + MAX_VISIBLE_ITEMS * ITEM_HEIGHT + 10, 0x888888);
        }
        
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        
        int scroll = org.lwjgl.input.Mouse.getDWheel();
        if (scroll != 0 && modpacks.size() > MAX_VISIBLE_ITEMS) {
            scrollOffset = Math.max(0, Math.min(modpacks.size() - MAX_VISIBLE_ITEMS, scrollOffset - scroll));
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        
        if (mouseButton == 0) {
            int startY = 60;
            int listWidth = 400;
            int listX = (width - listWidth) / 2;
            
            for (int i = 0; i < Math.min(modpacks.size(), MAX_VISIBLE_ITEMS); i++) {
                int index = i + scrollOffset;
                if (index >= modpacks.size()) break;
                
                int itemY = startY + i * ITEM_HEIGHT;
                if (mouseX >= listX && mouseX <= listX + listWidth && 
                    mouseY >= itemY && mouseY <= itemY + ITEM_HEIGHT) {
                    selectedIndex = index;
                    updateButtonStates();
                    break;
                }
            }
        }
    }

    private void updateButtonStates() {
        selectButton.enabled = (selectedIndex >= 0 && selectedIndex < modpacks.size());
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    /**
     * Représente une option de modpack
     */
    public static class ModpackOption {
        public final String name;
        public final String version;
        public final String description;

        public ModpackOption(String name, String version, String description) {
            this.name = name;
            this.version = version;
            this.description = description;
        }
    }
}