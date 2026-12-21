package pl.skidam.automodpack_loader_core_forge.preload;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import pl.skidam.automodpack_loader_core_forge.config.ConfigManager;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

public class PreloadServerSyncTest {

    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    private String previousUserDirectory;
    private HttpServer server;

    @Before
    public void setUp() {
        previousUserDirectory = System.getProperty("user.dir");
        Preload.reset();
    }

    @After
    public void tearDown() {
        Preload.reset();
        if (server != null) {
            server.stop(0);
        }
        System.setProperty("user.dir", previousUserDirectory);
    }

    @Test
    public void preloadsServerManifestAndDownloadsOnlyChangedFiles() throws Exception {
        Path gameDirectory = temporaryFolder.getRoot().toPath();
        System.setProperty("user.dir", gameDirectory.toString());

        byte[] jarBytes = "jar-data-from-host".getBytes(StandardCharsets.UTF_8);
        String sha1 = sha1(jarBytes);
        String manifest = createManifest("Pack", "/mods/client mod.jar", jarBytes.length, sha1);
        AtomicInteger manifestRequests = new AtomicInteger();
        AtomicInteger fileRequests = new AtomicInteger();
        AtomicBoolean sha1HeaderWasCorrect = new AtomicBoolean();
        server = createServer(manifest, jarBytes, manifestRequests, fileRequests, sha1HeaderWasCorrect);

        String modpackUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/modpack/Pack";
        saveClientConfig(gameDirectory, modpackUrl);

        Preload.init();

        Path installedJar = gameDirectory.resolve("mods/client mod.jar");
        assertArrayEquals(jarBytes, Files.readAllBytes(installedJar));
        assertEquals(1, manifestRequests.get());
        assertEquals(1, fileRequests.get());
        assertTrue(sha1HeaderWasCorrect.get());

        Preload.reset();
        Preload.init();
        assertEquals(2, manifestRequests.get());
        assertEquals("Matching files should not be downloaded again", 1, fileRequests.get());
    }

    @Test
    public void failedHashVerificationDoesNotReplaceInstalledFile() throws Exception {
        Path gameDirectory = temporaryFolder.getRoot().toPath();
        System.setProperty("user.dir", gameDirectory.toString());

        byte[] currentJar = "currently installed jar".getBytes(StandardCharsets.UTF_8);
        byte[] corruptDownload = "corrupt download".getBytes(StandardCharsets.UTF_8);
        String expectedSha1 = sha1("expected jar bytes".getBytes(StandardCharsets.UTF_8));
        String manifest = createManifest("Pack", "/mods/client.jar", 20, expectedSha1);
        AtomicInteger manifestRequests = new AtomicInteger();
        AtomicInteger fileRequests = new AtomicInteger();
        AtomicBoolean sha1HeaderWasCorrect = new AtomicBoolean();
        server = createServer(manifest, corruptDownload, manifestRequests, fileRequests, sha1HeaderWasCorrect);

        String modpackUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/modpack/Pack";
        saveClientConfig(gameDirectory, modpackUrl);
        Path installedJar = gameDirectory.resolve("mods/client.jar");
        Files.createDirectories(installedJar.getParent());
        Files.write(installedJar, currentJar);

        try {
            Preload.init();
            fail("A bad file hash must stop modpack synchronization");
        } catch (IllegalStateException expected) {
            assertTrue(expected.getMessage().contains("Could not prepare"));
        }

        assertArrayEquals(currentJar, Files.readAllBytes(installedJar));
        assertFalse(Files.exists(installedJar.resolveSibling("client.jar.part")));
        assertEquals(3, fileRequests.get());
    }

    @Test(expected = IllegalArgumentException.class)
    public void refusesManifestPathsOutsideTheGameDirectory() {
        pl.skidam.automodpack_loader_core_forge.client.ModpackUtils.resolveManifestFile(
                temporaryFolder.getRoot().toPath(),
                "/../../outside.jar");
    }

    private HttpServer createServer(
            String manifest,
            byte[] jarBytes,
            AtomicInteger manifestRequests,
            AtomicInteger fileRequests,
            AtomicBoolean sha1HeaderWasCorrect) throws IOException {
        HttpServer httpServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        httpServer.createContext("/", exchange -> {
            String requestPath = exchange.getRequestURI().getRawPath();
            if ("/modpack/Pack".equals(requestPath)) {
                manifestRequests.incrementAndGet();
                respond(exchange, 200, manifest.getBytes(StandardCharsets.UTF_8));
            } else if (requestPath.startsWith("/file/Pack/")) {
                fileRequests.incrementAndGet();
                sha1HeaderWasCorrect.set(sha1(jarBytes).equals(exchange.getRequestHeaders().getFirst("sha1")));
                respond(exchange, 200, jarBytes);
            } else {
                respond(exchange, 404, new byte[0]);
            }
        });
        httpServer.start();
        return httpServer;
    }

    private String createManifest(String modpackName, String file, long size, String sha1) {
        ConfigManager.ServerModpackContent content = new ConfigManager.ServerModpackContent();
        content.modpackName = modpackName;
        ConfigManager.ServerModpackFile item = new ConfigManager.ServerModpackFile();
        item.file = file;
        item.sha1 = sha1;
        item.size = Long.toString(size);
        item.type = "mod";
        content.list.add(item);
        return new Gson().toJson(content);
    }

    private void saveClientConfig(Path gameDirectory, String modpackUrl) throws IOException {
        ConfigManager.ClientConfig clientConfig = new ConfigManager.ClientConfig();
        clientConfig.selectedModpack = "Pack";
        clientConfig.installedModpacks.put("Pack", modpackUrl);
        Path configFile = gameDirectory.resolve("config/automodpack/automodpack_client.json");
        ConfigManager.saveConfig(configFile, clientConfig);
    }

    private static void respond(HttpExchange exchange, int status, byte[] body) throws IOException {
        exchange.sendResponseHeaders(status, body.length);
        try {
            exchange.getResponseBody().write(body);
        } finally {
            exchange.close();
        }
    }

    private static String sha1(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1").digest(bytes);
            StringBuilder result = new StringBuilder();
            for (byte value : digest) {
                result.append(String.format("%02x", value & 0xff));
            }
            return result.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Could not calculate SHA-1", e);
        }
    }
}
