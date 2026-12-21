package pl.skidam.automodpack_loader_core_forge;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AutoModpackForgeModTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void readsMinecraftPortFromServerProperties() throws Exception {
        Files.write(temporaryDirectory.resolve("server.properties"),
                "server-port=25595".getBytes(StandardCharsets.ISO_8859_1));

        assertEquals(25595, AutoModpackForgeMod.readServerPort(temporaryDirectory));
    }

    @Test
    void defaultsToMinecraftPortWhenServerPropertiesAreMissing() {
        assertEquals(25565, AutoModpackForgeMod.readServerPort(temporaryDirectory));
    }

    @Test
    void defaultsToMinecraftPortWhenConfiguredPortIsInvalid() throws Exception {
        Files.write(temporaryDirectory.resolve("server.properties"),
                "server-port=invalid".getBytes(StandardCharsets.ISO_8859_1));

        assertEquals(25565, AutoModpackForgeMod.readServerPort(temporaryDirectory));
    }
}
