package pl.skidam.automodpack_core.utils;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import pl.skidam.automodpack_core.GlobalVariables;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

public class Json {

    public static JsonObject readJson(Path path) {
        try {
            String content = new String(Files.readAllBytes(path));
            return GlobalVariables.GSON.fromJson(content, JsonObject.class);
        } catch (IOException e) {
            GlobalVariables.LOGGER.error("Error reading JSON file: " + path, e);
            return new JsonObject();
        }
    }

    public static void writeJson(Path path, JsonObject json) {
        try {
            Gson gson = new GsonBuilder().setPrettyPrinting().create();
            String content = gson.toJson(json);
            Files.write(path, content.getBytes());
        } catch (IOException e) {
            GlobalVariables.LOGGER.error("Error writing JSON file: " + path, e);
        }
    }

    public static void updateJson(Path path, Map<String, Object> updates) {
        JsonObject json = readJson(path);
        for (Map.Entry<String, Object> entry : updates.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (value instanceof String) {
                json.addProperty(key, (String) value);
            } else if (value instanceof Number) {
                json.addProperty(key, (Number) value);
            } else if (value instanceof Boolean) {
                json.addProperty(key, (Boolean) value);
            } else if (value instanceof JsonElement) {
                json.add(key, (JsonElement) value);
            }
        }
        writeJson(path, json);
    }
}
