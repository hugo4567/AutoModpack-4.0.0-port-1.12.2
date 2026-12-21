package pl.skidam.automodpack_core.modpack;

import pl.skidam.automodpack_core.GlobalVariables;
import pl.skidam.automodpack_core.config.ConfigTools;
import pl.skidam.automodpack_core.config.Jsons;
import pl.skidam.automodpack_core.utils.CustomFileUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

public class Modpack {

    public Map<String, ModpackContent> modpacks = new HashMap<>();

    public Modpack() {
        loadModpacks();
    }

    public void loadModpacks() {
        Path cwd = Paths.get(System.getProperty("user.dir"));
        Path modpackDir = cwd.resolve(GlobalVariables.config.selectedModpackDir);

        if (!Files.exists(modpackDir)) {
            try {
                Files.createDirectories(modpackDir);
            } catch (IOException e) {
                GlobalVariables.LOGGER.error("Failed to create modpack directory", e);
            }
        }

        try {
            Files.list(modpackDir).forEach(path -> {
                if (Files.isDirectory(path)) {
                    String modpackName = path.getFileName().toString();
                    ModpackContent content = new ModpackContent(modpackName, path, cwd, GlobalVariables.config.syncedFiles, GlobalVariables.config.allowEditsInFiles);
                    modpacks.put(modpackName, content);
                }
            });
        } catch (IOException e) {
            GlobalVariables.LOGGER.error("Failed to load modpacks", e);
        }

        if (modpacks.isEmpty()) {
            String modpackName = "default";
            Path modpackPath = modpackDir.resolve(modpackName);
            try {
                Files.createDirectories(modpackPath);
            } catch (IOException e) {
                GlobalVariables.LOGGER.error("Failed to create default modpack directory", e);
            }
            ModpackContent content = new ModpackContent(modpackName, modpackPath, cwd, GlobalVariables.config.syncedFiles, GlobalVariables.config.allowEditsInFiles);
            modpacks.put(modpackName, content);
        }
    }

    public ModpackContent getModpack(String modpackName) {
        ModpackContent content = modpacks.get(modpackName);
        if (content == null) {
            GlobalVariables.LOGGER.error("Modpack {} not found", modpackName);
            return null;
        }
        return content;
    }

    public void saveModpackContent(String modpackName) {
        ModpackContent content = getModpack(modpackName);
        if (content != null) {
            content.save();
        }
    }

    public void deleteModpack(String modpackName) {
        ModpackContent content = getModpack(modpackName);
        if (content != null) {
            try {
                Files.walk(content.getModpackPath())
                    .sorted((p1, p2) -> -p1.compareTo(p2))
                    .forEach(path -> {
                        try {
                            Files.delete(path);
                        } catch (IOException e) {
                            GlobalVariables.LOGGER.error("Failed to delete file: " + path, e);
                        }
                    });
            } catch (IOException e) {
                GlobalVariables.LOGGER.error("Failed to delete modpack directory", e);
            }
            modpacks.remove(modpackName);
        }
    }

    public void createModpack(String modpackName) {
        Path modpackDir = Paths.get(GlobalVariables.config.selectedModpackDir);
        Path modpackPath = modpackDir.resolve(modpackName);
        try {
            Files.createDirectories(modpackPath);
        } catch (IOException e) {
            GlobalVariables.LOGGER.error("Failed to create modpack directory", e);
        }
        ModpackContent content = new ModpackContent(modpackName, modpackPath, Paths.get(System.getProperty("user.dir")), GlobalVariables.config.syncedFiles, GlobalVariables.config.allowEditsInFiles);
        modpacks.put(modpackName, content);
    }

    public void renameModpack(String oldName, String newName) {
        ModpackContent content = getModpack(oldName);
        if (content != null) {
            Path oldPath = content.getModpackPath();
            Path newPath = oldPath.resolveSibling(newName);
            try {
                Files.move(oldPath, newPath);
            } catch (IOException e) {
                GlobalVariables.LOGGER.error("Failed to rename modpack", e);
            }
            modpacks.remove(oldName);
            modpacks.put(newName, new ModpackContent(newName, newPath, Paths.get(System.getProperty("user.dir")), GlobalVariables.config.syncedFiles, GlobalVariables.config.allowEditsInFiles));
        }
    }

    public void copyModpack(String sourceName, String targetName) {
        ModpackContent sourceContent = getModpack(sourceName);
        if (sourceContent != null) {
            Path sourcePath = sourceContent.getModpackPath();
            Path targetPath = sourcePath.resolveSibling(targetName);
            try {
                Files.walkFileTree(sourcePath, new CustomFileUtils.CopyFileVisitor(targetPath));
            } catch (IOException e) {
                GlobalVariables.LOGGER.error("Failed to copy modpack", e);
            }
            modpacks.put(targetName, new ModpackContent(targetName, targetPath, Paths.get(System.getProperty("user.dir")), GlobalVariables.config.syncedFiles, GlobalVariables.config.allowEditsInFiles));
        }
    }
}
