package pl.skidam.automodpack_loader_core_forge.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pl.skidam.automodpack_loader_core_forge.config.ConfigManager;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ManagedServerModsTest {

    @TempDir
    Path gameDirectory;

    @Test
    void removesOnlyUnchangedModsNoLongerListedByThatServer() throws Exception {
        Path mods = Files.createDirectories(gameDirectory.resolve("mods"));
        byte[] oldBytes = bytes("old managed jar");
        byte[] currentBytes = bytes("current managed jar");
        byte[] personalBytes = bytes("personal jar");
        Files.write(mods.resolve("old.jar"), oldBytes);
        Files.write(mods.resolve("current.jar"), currentBytes);
        Files.write(mods.resolve("personal.jar"), personalBytes);
        ManagedServerMods.synchronize(gameDirectory, "http://server:25566/modpack/server",
                manifest("old.jar", oldBytes, "current.jar", currentBytes));

        ConfigManager.ServerModpackContent updated = manifest("current.jar", currentBytes);
        assertTrue(ManagedServerMods.hasChanges(
                gameDirectory, "http://server:25566/modpack/server", updated));
        ManagedServerMods.synchronize(gameDirectory, "http://server:25566/modpack/server", updated);

        assertFalse(Files.exists(mods.resolve("old.jar")));
        assertArrayEquals(currentBytes, Files.readAllBytes(mods.resolve("current.jar")));
        assertArrayEquals(personalBytes, Files.readAllBytes(mods.resolve("personal.jar")));
    }

    @Test
    void preservesChangedManagedFilesAndFilesStillClaimedByAnotherServer() throws Exception {
        Path mods = Files.createDirectories(gameDirectory.resolve("mods"));
        byte[] managedBytes = bytes("managed");
        ManagedServerMods.synchronize(gameDirectory, "http://one:25566/modpack/server",
                manifest("shared.jar", managedBytes));
        ManagedServerMods.synchronize(gameDirectory, "http://two:25566/modpack/server",
                manifest("shared.jar", managedBytes));
        byte[] editedBytes = bytes("edited by player");
        Files.write(mods.resolve("shared.jar"), editedBytes);

        ManagedServerMods.synchronize(gameDirectory, "http://one:25566/modpack/server",
                new ConfigManager.ServerModpackContent());

        assertArrayEquals(editedBytes, Files.readAllBytes(mods.resolve("shared.jar")));
    }

    @Test
    void failedOrIncompleteDownloadDoesNotRetirePreviousManagedFiles() throws Exception {
        Path mods = Files.createDirectories(gameDirectory.resolve("mods"));
        byte[] oldBytes = bytes("old managed jar");
        Files.write(mods.resolve("old.jar"), oldBytes);
        ManagedServerMods.synchronize(gameDirectory, "http://server:25566/modpack/server",
                manifest("old.jar", oldBytes));
        ConfigManager.ServerModpackContent incomplete = manifest("new.jar", bytes("new managed jar"));

        assertTrue(ManagedServerMods.hasChanges(gameDirectory,
                "http://server:25566/modpack/server", incomplete));
        assertThrows(IOException.class, () -> ManagedServerMods.synchronize(
                gameDirectory, "http://server:25566/modpack/server", incomplete));

        assertArrayEquals(oldBytes, Files.readAllBytes(mods.resolve("old.jar")));
    }

    private static ConfigManager.ServerModpackContent manifest(Object... values) throws IOException {
        ConfigManager.ServerModpackContent content = new ConfigManager.ServerModpackContent();
        content.modpackName = "server";
        for (int i = 0; i < values.length; i += 2) {
            String name = (String) values[i];
            byte[] data = (byte[]) values[i + 1];
            ConfigManager.ServerModpackFile file = new ConfigManager.ServerModpackFile();
            file.file = "/mods/" + name;
            file.sha1 = ModpackUtils.calculateSha1(data);
            file.size = Integer.toString(data.length);
            file.type = "mod";
            content.list.add(file);
        }
        return content;
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
