package pl.skidam.automodpack_core.utils;

import pl.skidam.automodpack_core.GlobalVariables;
import pl.skidam.automodpack_core.config.Jsons;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;

public class ModpackContentTools {

    public static String getFileType(String file) {
        if (file.startsWith("/mods/") && file.endsWith(".jar")) {
            return "mod";
        } else if (file.startsWith("/config/")) {
            return "config";
        } else if (file.startsWith("/shaders/")) {
            return "shader";
        } else if (file.startsWith("/resourcepacks/")) {
            return "resourcepack";
        } else if (file.startsWith("/options.txt")) {
            return "options";
        } else {
            return "unknown";
        }
    }

    public static Optional<Path> getModpackContentFile(String modpackName) {
        Path modpackDir = Paths.get(GlobalVariables.config.selectedModpackDir).resolve(modpackName);
        return Optional.of(modpackDir.resolve("modpack-content.json"));
    }

    public static Optional<Path> getModpackPath(String modpackName) {
        Path modpackDir = Paths.get(GlobalVariables.config.selectedModpackDir).resolve(modpackName);
        return Optional.of(modpackDir);
    }
}
