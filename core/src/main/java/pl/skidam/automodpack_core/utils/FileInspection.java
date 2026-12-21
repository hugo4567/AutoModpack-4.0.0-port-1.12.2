package pl.skidam.automodpack_core.utils;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.moandjiezana.toml.Toml;
import pl.skidam.automodpack_core.GlobalVariables;
import pl.skidam.automodpack_core.loader.LoaderService;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

public class FileInspection {

    public static boolean isMod(Path file) {
        if (!file.getFileName().toString().endsWith(".jar")) {
            return false;
        }

        return getModID(file) != null;
    }

    public static Path getAutoModpackJar() {
        try {
            URI uri = FileInspection.class.getProtectionDomain().getCodeSource().getLocation().toURI();
            String path = uri.getPath();
            int index = path.indexOf('!');
            if (index != -1) {
                path = path.substring(0, index);
            }

            index = path.indexOf('#');
            if (index != -1) {
                path = path.substring(0, index);
            }

            if (System.getProperty("os.name").toLowerCase().contains("win")) {
                if (path.startsWith("/")) {
                    path = path.substring(1);
                }
            }

            return Paths.get(path).toAbsolutePath().normalize();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static String getModID(Path file) {
        if (!file.getFileName().toString().endsWith(".jar")) {
            return null;
        }

        String modID = null;

        try (ZipFile zipFile = new ZipFile(file.toFile())) {
            ZipEntry entry = null;
            if (zipFile.getEntry("fabric.mod.json") != null) {
                entry = zipFile.getEntry("fabric.mod.json");
            } else if (zipFile.getEntry("quilt.mod.json") != null) {
                entry = zipFile.getEntry("quilt.mod.json");
            } else if (zipFile.getEntry("META-INF/mods.toml") != null) {
                entry = zipFile.getEntry("META-INF/mods.toml");
            } else if (zipFile.getEntry("META-INF/neoforge.mods.toml") != null) {
                entry = zipFile.getEntry("META-INF/neoforge.mods.toml");
            }

            if (entry == null) {
                return null;
            }

            Gson gson = new Gson();
            try (InputStream stream = zipFile.getInputStream(entry);
                 BufferedReader reader = new BufferedReader(new InputStreamReader(stream))) {

                if (entry.getName().equals("META-INF/mods.toml") || entry.getName().equals("META-INF/neoforge.mods.toml")) {
                    Toml toml = new Toml().read(reader);
                    List<Map<String, Object>> mods = toml.getList("mods");
                    if (mods != null && !mods.isEmpty()) {
                        modID = (String) mods.get(0).get("modId");
                    }
                } else {
                    JsonObject json = gson.fromJson(reader, JsonObject.class);

                    if (entry.getName().equals("fabric.mod.json")) {
                        if (json.has("id")) {
                            modID = json.get("id").getAsString();
                        }
                    } else if (entry.getName().equals("quilt.mod.json") && json.has("quilt_loader")) {
                        JsonObject quiltLoader = json.get("quilt_loader").getAsJsonObject();
                        if (quiltLoader.has("id")) {
                            modID = quiltLoader.get("id").getAsString();
                        }
                    }
                }
            }
        } catch (ZipException ignored) {
        } catch (IOException e) {
            e.printStackTrace();
        }

        return modID;
    }

    // ... (keep other methods unchanged)

    private static final String forbiddenChars = "\\/:*\"<>|!?.";

    public static boolean isInValidFileName(String fileName) {
        for (char c : forbiddenChars.toCharArray()) {
            if (fileName.indexOf(c) != -1) {
                return true;
            }
        }

        return fileName.trim().isEmpty();
    }

    public static String fixFileName(String fileName) {
        for (char c : forbiddenChars.toCharArray()) {
            fileName = fileName.replace(c, '-');
        }

        return fileName.trim();
    }
}
