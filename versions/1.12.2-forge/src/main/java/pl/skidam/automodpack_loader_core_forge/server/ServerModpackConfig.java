package pl.skidam.automodpack_loader_core_forge.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Server-side overrides for automatic mod selection. */
public final class ServerModpackConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public List<String> include = new ArrayList<>();
    public List<String> exclude = new ArrayList<>();

    public static ServerModpackConfig load(Path file) throws IOException {
        if (!Files.exists(file)) {
            ServerModpackConfig config = new ServerModpackConfig();
            config.validate();
            Files.createDirectories(file.getParent());
            Files.write(file, GSON.toJson(config).getBytes(StandardCharsets.UTF_8));
            return config;
        }

        ServerModpackConfig config;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            config = GSON.fromJson(reader, ServerModpackConfig.class);
        } catch (JsonParseException e) {
            throw new IOException("Invalid server modpack configuration", e);
        }
        if (config == null) {
            throw new IOException("Server modpack configuration must be a JSON object");
        }
        config.validate();
        return config;
    }

    void validate() throws IOException {
        validateNames(include, "include");
        validateNames(exclude, "exclude");
    }

    private static void validateNames(List<String> names, String property) throws IOException {
        if (names == null) {
            throw new IOException("Server modpack configuration property '" + property + "' must be a list");
        }
        for (String name : names) {
            if (name == null || !name.matches("[A-Za-z0-9._-]+\\.jar")
                    || ".".equals(name) || "..".equals(name)
                    || ("include".equals(property)
                    && name.toLowerCase(Locale.ROOT).startsWith("automodpack"))) {
                throw new IOException("Invalid JAR filename in server modpack configuration: " + name);
            }
        }
    }
}
