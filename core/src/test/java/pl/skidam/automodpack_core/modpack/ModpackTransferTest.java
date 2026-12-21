package pl.skidam.automodpack_core.modpack;

import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.codec.http.DefaultFullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpMethod;
import io.netty.handler.codec.http.HttpVersion;
import io.netty.util.ReferenceCountUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pl.skidam.automodpack_core.GlobalVariables;
import pl.skidam.automodpack_core.config.Jsons;
import pl.skidam.automodpack_core.modpack.Modpack;
import pl.skidam.automodpack_core.netty.HttpServerHandler;
import pl.skidam.automodpack_core.utils.CustomFileUtils;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ModpackTransferTest {

    @TempDir
    Path tempDir;

    private Jsons.Config previousConfig;
    private Modpack previousModpack;
    private Path modpackDirectory;
    private Path jarFile;
    private byte[] jarBytes;
    private Path spacedJarFile;
    private byte[] spacedJarBytes;

    @BeforeEach
    void setUp() throws Exception {
        previousConfig = GlobalVariables.config;
        previousModpack = GlobalVariables.modpack;

        Path serverRoot = tempDir.resolve("server");
        Path modpackRoot = serverRoot.resolve("automodpack/modpack");
        modpackDirectory = modpackRoot.resolve("TestPack");
        jarFile = serverRoot.resolve("mods/client-mod.jar");
        jarBytes = "test jar payload".getBytes(StandardCharsets.UTF_8);
        Files.createDirectories(jarFile.getParent());
        Files.write(jarFile, jarBytes);
        spacedJarFile = serverRoot.resolve("mods/client mod.jar");
        spacedJarBytes = "jar with spaces".getBytes(StandardCharsets.UTF_8);
        Files.write(spacedJarFile, spacedJarBytes);
        Files.write(serverRoot.resolve("mods/server-only.jar"), new byte[]{1, 2, 3});
        Files.write(serverRoot.resolve("mods/readme.txt"), new byte[]{4, 5, 6});
        Path editableConfig = serverRoot.resolve("config/settings.toml");
        Files.createDirectories(editableConfig.getParent());
                Files.write(editableConfig, "enabled = true".getBytes(StandardCharsets.UTF_8));

        GlobalVariables.config = new Jsons.Config();
        GlobalVariables.config.selectedModpackDir = modpackRoot.toString();
        GlobalVariables.config.hostContentModpackDir = modpackRoot.toString();

        ModpackContent content = new ModpackContent(
            "TestPack",
            modpackDirectory,
            serverRoot,
            Arrays.asList("/mods/*.jar", "/config/*.toml", "!/mods/server-*.jar"),
                        Arrays.asList("/config/*.toml")
        );
        content.generate();

        GlobalVariables.modpack = new Modpack();
    }

    @AfterEach
    void restoreGlobalState() {
        GlobalVariables.config = previousConfig;
        GlobalVariables.modpack = previousModpack;
    }

    @Test
    void generatesJarManifestAndServesManifestAndJarBytes() throws Exception {
        Path manifestFile = modpackDirectory.resolve("modpack-content.json");
        assertTrue(Files.isRegularFile(manifestFile));

        Jsons.ModpackContentFields content = GlobalVariables.GSON.fromJson(
            new String(Files.readAllBytes(manifestFile), StandardCharsets.UTF_8),
            Jsons.ModpackContentFields.class
        );
        assertEquals("TestPack", content.modpackName);
        assertEquals(3, content.list.size());

        Jsons.ModpackContentItem item = content.list.stream()
            .filter(file -> file.file.equals("/mods/client-mod.jar"))
            .findFirst()
                        .orElseThrow(() -> new RuntimeException("Value not present"));
        assertEquals("/mods/client-mod.jar", item.file);
        assertEquals("mod", item.type);
        assertEquals(Long.toString(jarBytes.length), item.size);
        assertEquals(CustomFileUtils.getHash(jarFile, "SHA-1").orElseThrow(() -> new RuntimeException("Value not present")), item.sha1);
        assertTrue(content.list.stream()
            .anyMatch(file -> file.file.equals("/config/settings.toml") && file.editable));
        assertArrayEquals(jarBytes, Files.readAllBytes(modpackDirectory.resolve("mods/client-mod.jar")));
        assertArrayEquals(spacedJarBytes, Files.readAllBytes(modpackDirectory.resolve("mods/client mod.jar")));

        FullHttpResponse manifestResponse = request("/modpack/TestPack", null);
        try {
            assertEquals(200, manifestResponse.status().code());
            Jsons.ModpackContentFields servedContent = GlobalVariables.GSON.fromJson(
                manifestResponse.content().toString(StandardCharsets.UTF_8),
                Jsons.ModpackContentFields.class
            );
            assertTrue(servedContent.list.stream().anyMatch(file -> file.file.equals("/mods/client-mod.jar")));
        } finally {
            ReferenceCountUtil.release(manifestResponse);
        }

        FullHttpResponse jarResponse = request("/file/TestPack/mods/client-mod.jar", item.sha1);
        try {
            assertEquals(200, jarResponse.status().code());
            byte[] servedBytes = new byte[jarResponse.content().readableBytes()];
            jarResponse.content().getBytes(jarResponse.content().readerIndex(), servedBytes);
            assertArrayEquals(jarBytes, servedBytes);
        } finally {
            ReferenceCountUtil.release(jarResponse);
        }

        String spacedJarSha1 = CustomFileUtils.getHash(spacedJarFile, "SHA-1").orElseThrow(() -> new RuntimeException("Value not present"));
        FullHttpResponse spacedJarResponse = request("/file/TestPack/mods/client%20mod.jar", spacedJarSha1);
        try {
            assertEquals(200, spacedJarResponse.status().code());
            byte[] servedBytes = new byte[spacedJarResponse.content().readableBytes()];
            spacedJarResponse.content().getBytes(spacedJarResponse.content().readerIndex(), servedBytes);
            assertArrayEquals(spacedJarBytes, servedBytes);
        } finally {
            ReferenceCountUtil.release(spacedJarResponse);
        }

        FullHttpResponse invalidHashResponse = request("/file/TestPack/mods/client-mod.jar", "invalid");
        try {
            assertEquals(400, invalidHashResponse.status().code());
        } finally {
            ReferenceCountUtil.release(invalidHashResponse);
        }
    }

    @Test
    void rejectsFileRequestsOutsideTheModpackDirectory() {
        FullHttpResponse response = request("/file/TestPack/../../outside.jar", "any");
        try {
            assertEquals(400, response.status().code());
        } finally {
            ReferenceCountUtil.release(response);
        }
    }

    private FullHttpResponse request(String uri, String sha1) {
        EmbeddedChannel channel = new EmbeddedChannel(new HttpServerHandler());
        DefaultFullHttpRequest request = new DefaultFullHttpRequest(HttpVersion.HTTP_1_1, HttpMethod.GET, uri);
        if (sha1 != null) {
            request.headers().set("sha1", sha1);
        }

        channel.writeInbound(request);
        FullHttpResponse response = channel.readOutbound();
        channel.finishAndReleaseAll();
        assertNotNull(response, "HTTP handler did not produce a response");
        return response;
    }
}
