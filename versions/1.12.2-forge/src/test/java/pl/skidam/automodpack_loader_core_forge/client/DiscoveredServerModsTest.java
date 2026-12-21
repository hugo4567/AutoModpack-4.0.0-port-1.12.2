package pl.skidam.automodpack_loader_core_forge.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pl.skidam.automodpack_loader_core_forge.config.ConfigManager;

import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DiscoveredServerModsTest {

    @TempDir
    Path gameDirectory;

    @Test
    void acceptsOnlyJarsDirectlyInMods() {
        assertDoesNotThrow(() -> validate("/mods/example.jar"));
        assertThrows(IOException.class, () -> validate("/options.txt"));
        assertThrows(IOException.class, () -> validate("/mods/nested/example.jar"));
        assertThrows(IOException.class, () -> validate("/mods/example.txt"));
        assertThrows(IOException.class, () -> validate("/mods/../options.jar"));
    }

    private void validate(String file) throws IOException {
        ConfigManager.ServerModpackContent content = new ConfigManager.ServerModpackContent();
        content.modpackName = "server";
        ConfigManager.ServerModpackFile mod = new ConfigManager.ServerModpackFile();
        mod.file = file;
        mod.sha1 = "0123456789012345678901234567890123456789";
        content.list.add(mod);
        ModpackUtils.validateDiscoveredServerMods(content, gameDirectory);
    }
}