package pl.skidam.automodpack_loader_core_forge.server;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pl.skidam.automodpack_loader_core_forge.client.ModpackUpdater;
import pl.skidam.automodpack_loader_core_forge.client.ModpackUtils;
import pl.skidam.automodpack_loader_core_forge.config.ConfigManager;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerModpackHttpServerTest {

    @TempDir
    Path temporaryDirectory;

    private ServerModpackHttpServer server;
    private final Map<String, byte[]> expectedMods = new LinkedHashMap<>();

    @BeforeEach
    void startServer() throws IOException {
        Path modsDirectory = temporaryDirectory.resolve("server/mods");
        Files.createDirectories(modsDirectory);
        String actualModsPath = System.getProperty("automodpack.integration.mods");
        if (actualModsPath == null) {
            expectedMods.put("Chisel.jar", bytes("Chisel"));
            expectedMods.put("Harvest.jar", bytes("Harvest"));
            expectedMods.put("MalisisCore.jar", bytes("MalisisCore"));
            expectedMods.put("MalisisDoors.jar", bytes("MalisisDoors"));
        } else {
            try (Stream<Path> files = Files.list(java.nio.file.Paths.get(actualModsPath))) {
                for (Path file : (Iterable<Path>) files.filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar"))::iterator) {
                    expectedMods.put(file.getFileName().toString(), Files.readAllBytes(file));
                }
            }
            assertEquals(4, expectedMods.size(), "Expected the four integration test mods");
        }
        for (Map.Entry<String, byte[]> mod : expectedMods.entrySet()) {
            Files.write(modsDirectory.resolve(mod.getKey()), mod.getValue());
        }
        Files.write(modsDirectory.resolve("automodpack-1.12.2-forge.jar"), bytes("automodpack"));
        Files.write(modsDirectory.resolve("not-a-mod.txt"), bytes("not-a-mod"));

        server = new ServerModpackHttpServer(modsDirectory, ServerModpackHttpServer.DEFAULT_MODPACK_NAME,
                expectedMods.keySet());
        server.start(0);
    }

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    void servesAndSynchronizesOnlyServerModJars() throws Exception {
        String manifestUrl = manifestUrl();
        ConfigManager.ServerModpackContent manifest = ModpackUtils.fetchServerModpackContent(manifestUrl);

        assertEquals("server", manifest.modpackName);
        assertEquals(4, manifest.list.size());
        assertTrue(manifest.list.stream().allMatch(file -> file.file.startsWith("/mods/")));
        assertFalse(manifest.list.stream().anyMatch(file -> file.file.toLowerCase().contains("automodpack")));

        Path clientDirectory = temporaryDirectory.resolve("client");
        ModpackUtils.validateDiscoveredServerMods(manifest, clientDirectory);
        ModpackUpdater updater = new ModpackUpdater(manifest);
        updater.startServerUpdate(clientDirectory, manifestUrl);
        updater.waitForDownloads();

        for (Map.Entry<String, byte[]> mod : expectedMods.entrySet()) {
            assertArrayEquals(mod.getValue(), Files.readAllBytes(clientDirectory.resolve("mods").resolve(mod.getKey())));
        }
        assertFalse(Files.exists(clientDirectory.resolve("mods/automodpack-1.12.2-forge.jar")));
        assertFalse(ModpackUtils.isServerModpackUpdateAvailable(manifest, clientDirectory));
    }

    @Test
    void refusesPathsOutsideTheModsDirectoryAndUnknownFiles() throws Exception {
        assertEquals(404, getStatus("/file/server/config/secret.cfg"));
        assertEquals(404, getStatus("/file/server/mods/%2e%2e"));
        assertEquals(404, getStatus("/file/server/mods/%2e%2e%2fsecret.jar"));
        assertEquals(404, getStatus("/file/server/mods/missing.jar"));
    }

    @Test
    void doesNotServeFilesOutsideTheSelectedManifest() throws Exception {
        server.stop();
        server = new ServerModpackHttpServer(temporaryDirectory.resolve("server/mods"), "server",
                java.util.Collections.singleton("Chisel.jar"));
        server.start(0);

        ConfigManager.ServerModpackContent manifest = ModpackUtils.fetchServerModpackContent(manifestUrl());

        assertEquals(1, manifest.list.size());
        assertEquals("/mods/Chisel.jar", manifest.list.get(0).file);
        assertEquals(404, getStatus("/file/server/mods/Harvest.jar"));
        assertEquals(200, getStatus("/file/server/mods/Chisel.jar"));
    }

    private String manifestUrl() {
        return "http://127.0.0.1:" + server.getPort() + "/modpack/server";
    }

    private int getStatus(String path) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(
                "http://127.0.0.1:" + server.getPort() + path).openConnection();
        try {
            return connection.getResponseCode();
        } finally {
            connection.disconnect();
        }
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
