package pl.skidam.automodpack_core.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import pl.skidam.automodpack_core.GlobalVariables;
import pl.skidam.automodpack_core.modpack.ModpackContent;
import pl.skidam.automodpack_core.utils.CustomFileUtils;
import pl.skidam.automodpack_core.utils.WildCards;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Collections;

public class ConfigTools {

    public static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static void loadConfig() {
        Path configFile = GlobalVariables.automodpackDir.resolve("config.json");

        if (!Files.exists(configFile)) {
            GlobalVariables.config = new Jsons.Config();
            saveConfig();
        } else {
            try {
                String json = new String(Files.readAllBytes(configFile), StandardCharsets.UTF_8);
                GlobalVariables.config = GSON.fromJson(json, Jsons.Config.class);
            } catch (IOException e) {
                GlobalVariables.LOGGER.error("Failed to load config file", e);
                GlobalVariables.config = new Jsons.Config();
            }
        }

        GlobalVariables.SYNCED_FILES_CARDS = new WildCards(GlobalVariables.config.syncedFiles, Collections.emptySet());
        GlobalVariables.ALLOW_EDITS_IN_FILES_CARDS = new WildCards(GlobalVariables.config.allowEditsInFiles, Collections.emptySet());
    }

    public static void saveConfig() {
        Path configFile = GlobalVariables.automodpackDir.resolve("config.json");

        try {
            Files.createDirectories(configFile.getParent());
            Files.write(configFile, GSON.toJson(GlobalVariables.config).getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            GlobalVariables.LOGGER.error("Failed to save config file", e);
        }
    }

    public static void loadModpackContent() {
        Path modpackContentFile = Paths.get(GlobalVariables.config.selectedModpackDir, "modpack-content.json");

        if (!Files.exists(modpackContentFile)) {
            GlobalVariables.modpackContent = new Jsons.ModpackContent();
            saveModpackContent();
        } else {
            try {
                String json = new String(Files.readAllBytes(modpackContentFile), StandardCharsets.UTF_8);
                GlobalVariables.modpackContent = GSON.fromJson(json, Jsons.ModpackContent.class);
            } catch (IOException e) {
                GlobalVariables.LOGGER.error("Failed to load modpack content file", e);
                GlobalVariables.modpackContent = new Jsons.ModpackContent();
            }
        }
    }

    public static void saveModpackContent() {
        Path modpackContentFile = Paths.get(GlobalVariables.config.selectedModpackDir, "modpack-content.json");

        try {
            Files.createDirectories(modpackContentFile.getParent());
            Files.write(modpackContentFile, GSON.toJson(GlobalVariables.modpackContent).getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            GlobalVariables.LOGGER.error("Failed to save modpack content file", e);
        }
    }
}
