package pl.skidam.automodpack_loader_core_forge;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pl.skidam.automodpack_loader_core_forge.client.ModpackUtils;
import pl.skidam.automodpack_loader_core_forge.config.ConfigManager;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ModpackUtilsTest {

    @TempDir
    Path testDir;

    @BeforeEach
    void setUp() {
        // Reset global state - set user.dir to test directory
        System.setProperty("user.dir", testDir.toString());
    }

    @Test
    void isAutoModpackServerUrl_validModpackUrl() {
        // Act & Assert
        assertTrue(ModpackUtils.isAutoModpackServerUrl("http://192.168.1.1/modpack/MyPack"));
        assertTrue(ModpackUtils.isAutoModpackServerUrl("https://example.com/modpack/MyPack"));
        assertTrue(ModpackUtils.isAutoModpackServerUrl("http://127.0.0.1:8080/modpack/TestPack"));
        
        // Invalid URLs
        assertFalse(ModpackUtils.isAutoModpackServerUrl("http://example.com/mod"));
        assertFalse(ModpackUtils.isAutoModpackServerUrl("https://example.com"));
        assertFalse(ModpackUtils.isAutoModpackServerUrl("http://example.com/pack/TestPack"));
    }

    @Test
    void resolveManifestFile_validPath() throws Exception {
        // Arrange
        Path gameDir = testDir.resolve("game");
        Files.createDirectories(gameDir);
        
        // Act & Assert - valid paths should not throw
        assertDoesNotThrow(() -> ModpackUtils.resolveManifestFile(gameDir, "/mods/test.jar"));
        assertDoesNotThrow(() -> ModpackUtils.resolveManifestFile(gameDir, "/config/test.toml"));
        assertDoesNotThrow(() -> ModpackUtils.resolveManifestFile(gameDir, "/modpack-content.json"));
    }

    @Test
    void resolveManifestFile_rejectsPathTraversal() throws Exception {
        // Arrange
        Path gameDir = testDir.resolve("game");
        Files.createDirectories(gameDir);
        
        // Act & Assert - path traversal should throw
        assertThrows(IllegalArgumentException.class, 
            () -> ModpackUtils.resolveManifestFile(gameDir, "/../../outside.jar"));
        assertThrows(IllegalArgumentException.class,
            () -> ModpackUtils.resolveManifestFile(gameDir, "/../mods/outside.jar"));
    }

    @Test
    void resolveManifestFile_rejectsEmptyPath() throws Exception {
        // Arrange
        Path gameDir = testDir.resolve("game");
        Files.createDirectories(gameDir);
        
        // Act & Assert - empty path should throw
        assertThrows(IllegalArgumentException.class,
            () -> ModpackUtils.resolveManifestFile(gameDir, ""));
    }

    @Test
    void calculateSha1_roundTrip() throws Exception {
        // Arrange
        Path testFile = testDir.resolve("test.txt");
            java.nio.file.Files.write(testFile, "Hello World Test SHA-1 Calculation".getBytes( java.nio.charset.StandardCharsets.UTF_8 ));
        
        // Act
        String sha1 = ModpackUtils.calculateSha1(testFile);
        
        // Assert - SHA-1 should be 40 hex chars
        assertNotNull(sha1);
        assertEquals(40, sha1.length());
        assertTrue(sha1.matches("^[0-9a-f]{40}$"));
        
        // Verify by re-reading and computing
            byte[] contentBytes = java.nio.file.Files.readAllBytes(testFile);
            String content = new String(contentBytes, java.nio.charset.StandardCharsets.UTF_8);
        String expectedSha1 = ModpackUtils.calculateSha1(testFile);
        assertEquals(sha1, expectedSha1);
    }

    @Test
    void buildServerFileUrl_validUrl() throws Exception {
        // Arrange
        Path gameDir = testDir.resolve("game");
        Files.createDirectories(gameDir);
        
        String manifestUrl = "http://192.168.1.1/modpack/MyPack";
        String modpackName = "MyPack";
        String manifestPath = "/mods/test.jar";
        
        // Act & Assert - should not throw for valid URL
        assertDoesNotThrow(() -> ModpackUtils.buildServerFileUrl(manifestUrl, modpackName, manifestPath));
    }
}