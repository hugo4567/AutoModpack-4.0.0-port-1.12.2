package pl.skidam.automodpack_loader_core_forge.server;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ServerModpackSelectorTest {

    @Test
    void selectsJarsThatSatisfyClientChecksAndGroupsModsFromOneJar() throws Exception {
        Map<String, Map<String, String>> modsByFile = new LinkedHashMap<>();
        modsByFile.put("shared.jar", versions("library", "1", "blocks", "1"));
        modsByFile.put("content.jar", versions("decorations", "1"));
        modsByFile.put("server-only.jar", versions("serveradmin", "1"));

        Set<String> selected = ServerModpackSelector.selectFiles(
                modsByFile.keySet(), modsByFile, new ServerModpackConfig(), clientChecks());

        assertEquals(new LinkedHashSet<>(Arrays.asList("shared.jar", "content.jar")), selected);
    }

    @Test
    void explicitInclusionsAreHonoredButExclusionsAlwaysWin() throws Exception {
        Map<String, Map<String, String>> modsByFile = Collections.singletonMap(
                "optional.jar", Collections.singletonMap("optional", "1"));
        ServerModpackConfig config = new ServerModpackConfig();
        config.include.add("optional.jar");
        config.exclude.add("optional.jar");

        Set<String> selected = ServerModpackSelector.selectFiles(
                modsByFile.keySet(), modsByFile, config, ignored -> Collections.emptySet());

        assertEquals(Collections.emptySet(), selected);
    }

    @Test
    void detectsCustomNetworkChecksAffectedByRemovingOneJar() throws Exception {
        Map<String, Map<String, String>> modsByFile = new LinkedHashMap<>();
        modsByFile.put("gate.jar", Collections.singletonMap("gate", "1"));
        modsByFile.put("independent.jar", Collections.singletonMap("independent", "1"));

        Set<String> selected = ServerModpackSelector.selectFiles(
                modsByFile.keySet(), modsByFile, new ServerModpackConfig(),
                clientMods -> clientMods.containsKey("gate")
                        ? Collections.emptySet() : Collections.singleton("custom-check"));

        assertEquals(Collections.singleton("gate.jar"), selected);
    }

    @Test
    void rejectsConfigurationPathsAndMissingExplicitInclusions() {
        Map<String, Map<String, String>> modsByFile = Collections.singletonMap(
                "valid.jar", Collections.singletonMap("mod", "1"));
        ServerModpackConfig traversal = new ServerModpackConfig();
        traversal.exclude.add("../secret.jar");
        assertThrows(IOException.class, () -> ServerModpackSelector.selectFiles(
                modsByFile.keySet(), modsByFile, traversal, ignored -> Collections.emptySet()));

        ServerModpackConfig missing = new ServerModpackConfig();
        missing.include.add("client-only.jar");
        assertThrows(IOException.class, () -> ServerModpackSelector.selectFiles(
                modsByFile.keySet(), modsByFile, missing, ignored -> Collections.emptySet()));
    }

    private static ServerModpackSelector.CompatibilityChecker clientChecks() {
        return clientMods -> {
            Set<String> rejected = new LinkedHashSet<>();
            if (!clientMods.containsKey("library")) {
                rejected.add("library");
            }
            if (!clientMods.containsKey("blocks")) {
                rejected.add("blocks");
            }
            if (!clientMods.containsKey("decorations")) {
                rejected.add("decorations");
            }
            return rejected;
        };
    }

    private static Map<String, String> versions(String... pairs) {
        Map<String, String> result = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            result.put(pairs[i], pairs[i + 1]);
        }
        return result;
    }
}
