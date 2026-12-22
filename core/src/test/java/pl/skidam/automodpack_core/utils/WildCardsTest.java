package pl.skidam.automodpack_core.utils;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pl.skidam.automodpack_core.GlobalVariables;
import pl.skidam.automodpack_core.config.Jsons;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WildCardsTest {

    @TempDir
    Path testFilesDir;

    @BeforeEach
    void setUp() {
        GlobalVariables.config = new Jsons.Config();
    }

    @Test
    void matchesAnExactConfiguredPath() throws Exception {
        Path file = Files.createFile(testFilesDir.resolve("included.txt"));
        // Normalise le chemin pour les deux OS : sur Windows le chemin absolu
        // commence par "C:/..." (préfixe "/" requis), sur Linux il commence
        // déjà par "/" (un double "//" casserait la comparaison dans WildCards).
        String path = file.toString().replace(File.separator, "/");
        String pattern = path.startsWith("/") ? path : "/" + path;
        WildCards wildCards = new WildCards(Arrays.asList(pattern), Collections.emptySet());

        assertTrue(wildCards.isMatch(file.toString()));
    }

    @Test
    void rejectsBlacklistedExactPath() throws Exception {
        Path file = Files.createFile(testFilesDir.resolve("excluded.txt"));
        String path = file.toString().replace(File.separator, "/");
        // Le marqueur "!" de blacklist doit précéder le "/" (WildCards vérifie
        // startsWith("!") sur la chaîne entière).
        String pattern = "!" + (path.startsWith("/") ? "" : "/") + path;
        WildCards wildCards = new WildCards(Arrays.asList(pattern), Collections.emptySet());

        assertFalse(wildCards.isMatch(file.toString()));
    }
}
