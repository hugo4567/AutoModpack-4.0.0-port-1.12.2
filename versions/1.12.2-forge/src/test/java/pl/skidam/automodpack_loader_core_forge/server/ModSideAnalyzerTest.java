package pl.skidam.automodpack_loader_core_forge.server;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests du classement côté client/serveur basé sur la liste de mods du handshake FML
 * (FMLHandshakeServerState, état HELLO) : BOTH / SERVER_ONLY / CLIENT_ONLY.
 */
class ModSideAnalyzerTest {

    @Test
    void classifySharedModAsBoth() {
        Map<String, String> server = versions("shared", "1.0", "serveronly", "2.0");
        Map<String, String> client = versions("shared", "1.0");

        assertEquals(ModSideAnalyzer.ModSide.BOTH, ModSideAnalyzer.analyze("shared", server, client));
        assertEquals(ModSideAnalyzer.ModSide.SERVER_ONLY, ModSideAnalyzer.analyze("serveronly", server, client));
        assertEquals(ModSideAnalyzer.ModSide.CLIENT_ONLY, ModSideAnalyzer.analyze("clientonly", server, client));
    }

    @Test
    void analyzeAllGroupsServerModsFirstThenClientOptionals() {
        // Scénario admin : zip client = mods optionnels + AutoModpack ;
        // le serveur a ses propres mods + ceux partagés.
        Map<String, String> server = versions("automodpack", "4.0", "requiredcontent", "1.2");
        Map<String, String> client = versions(
                "automodpack", "4.0", "requiredcontent", "1.2", "optifine", "1.0", "hudmods", "3.1");

        Map<String, ModSideAnalyzer.ModSide> sides = ModSideAnalyzer.analyzeAll(server, client);

        assertEquals(ModSideAnalyzer.ModSide.BOTH, sides.get("automodpack"));
        assertEquals(ModSideAnalyzer.ModSide.BOTH, sides.get("requiredcontent"));
        assertEquals(ModSideAnalyzer.ModSide.CLIENT_ONLY, sides.get("optifine"));
        assertEquals(ModSideAnalyzer.ModSide.CLIENT_ONLY, sides.get("hudmods"));
        // Ordre stable : mods serveur d'abord, puis optionnels client.
        assertEquals(Arrays.asList("automodpack", "requiredcontent", "optifine", "hudmods"),
                new java.util.ArrayList<>(sides.keySet()));
    }

    @Test
    void missingOnClientDetectsAbsentAndVersionMismatch() {
        Map<String, String> server = versions("content", "1.2", "gate", "3.0");
        Map<String, String> client = versions("content", "1.1", "gate", "3.0");

        Set<String> expected = new LinkedHashSet<>(Arrays.asList("content"));
        assertEquals(expected, ModSideAnalyzer.missingOnClient(server, client));

        // Client vide (zip non installé) : tout est manquant.
        assertEquals(new LinkedHashSet<>(Arrays.asList("content", "gate")),
                ModSideAnalyzer.missingOnClient(server, Collections.emptyMap()));
    }

    @Test
    void clientOnlyModsListsAdminOptionalsNeverServedBack() {
        Map<String, String> server = versions("requiredcontent", "1.2");
        Map<String, String> client = versions("requiredcontent", "1.2", "optifine", "1.0", "journeymap", "5.0");

        Set<String> expected = new LinkedHashSet<>(Arrays.asList("optifine", "journeymap"));
        assertEquals(expected, ModSideAnalyzer.clientOnlyMods(server, client));
        assertTrue(ModSideAnalyzer.clientOnlyMods(server, Collections.emptyMap()).isEmpty());
    }

    @Test
    void nullListsAreHandledSafely() {
        assertEquals(ModSideAnalyzer.ModSide.CLIENT_ONLY, ModSideAnalyzer.analyze("x", null, null));
        assertTrue(ModSideAnalyzer.analyzeAll(null, null).isEmpty());
        assertTrue(ModSideAnalyzer.missingOnClient(null, null).isEmpty());
        assertTrue(ModSideAnalyzer.clientOnlyMods(null, null).isEmpty());
    }

    private static Map<String, String> versions(String... pairs) {
        Map<String, String> result = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            result.put(pairs[i], pairs[i + 1]);
        }
        return result;
    }
}