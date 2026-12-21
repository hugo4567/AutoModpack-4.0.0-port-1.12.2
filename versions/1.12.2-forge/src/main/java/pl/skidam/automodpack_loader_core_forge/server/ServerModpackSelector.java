package pl.skidam.automodpack_loader_core_forge.server;

import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.internal.NetworkModHolder;
import net.minecraftforge.fml.relauncher.Side;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Selects server JARs required by Forge client-side compatibility checks. */
public final class ServerModpackSelector {

    private ServerModpackSelector() {
    }

    public static Set<String> selectForgeRequiredMods(Path modsDirectory, ServerModpackConfig config)
            throws IOException {
        config.validate();
        Path root = modsDirectory.toRealPath();
        Set<String> availableFiles = new LinkedHashSet<>();
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(root)) {
            for (Path entry : entries) {
                String name = entry.getFileName().toString();
                if (!Files.isSymbolicLink(entry) && Files.isRegularFile(entry, LinkOption.NOFOLLOW_LINKS)
                        && name.toLowerCase(java.util.Locale.ROOT).endsWith(".jar")
                        && !name.toLowerCase(java.util.Locale.ROOT).startsWith("automodpack")) {
                    availableFiles.add(name);
                }
            }
        }

        Map<String, String> allServerMods = new LinkedHashMap<>();
        Map<String, Map<String, String>> modsByFile = new LinkedHashMap<>();
        Map<String, String> sourceByModId = new LinkedHashMap<>();
        for (ModContainer container : Loader.instance().getActiveModList()) {
            String modId = container.getModId();
            allServerMods.put(modId, container.getVersion());
            if (container.getSource() == null) {
                continue;
            }

            Path source;
            try {
                source = container.getSource().toPath().toRealPath();
            } catch (IOException e) {
                continue;
            }
            if (!root.equals(source.getParent())) {
                continue;
            }
            String fileName = source.getFileName().toString();
            if (!availableFiles.contains(fileName)) {
                continue;
            }
            String previousSource = sourceByModId.put(modId, fileName);
            if (previousSource != null && !previousSource.equals(fileName)) {
                throw new IOException("Forge reports mod " + modId + " from multiple JAR files");
            }
            modsByFile.computeIfAbsent(fileName, ignored -> new LinkedHashMap<>())
                    .put(modId, container.getVersion());
        }

        CompatibilityChecker checker = clientMods -> {
            Set<String> rejected = new LinkedHashSet<>();
            for (Map.Entry<ModContainer, NetworkModHolder> entry
                    : NetworkRegistry.INSTANCE.registry().entrySet()) {
                if (entry.getValue().checkCompatible(clientMods, Side.CLIENT) != null) {
                    rejected.add(entry.getKey().getModId());
                }
            }
            return rejected;
        };
        return selectFiles(availableFiles, modsByFile, allServerMods, config, checker);
    }

    static Set<String> selectFiles(
            Set<String> availableFiles,
            Map<String, Map<String, String>> modsByFile,
            ServerModpackConfig config,
            CompatibilityChecker checker) throws IOException {
        Map<String, String> allMods = new LinkedHashMap<>();
        for (Map<String, String> mods : modsByFile.values()) {
            for (Map.Entry<String, String> mod : mods.entrySet()) {
                if (allMods.put(mod.getKey(), mod.getValue()) != null) {
                    throw new IOException("Duplicate Forge mod id in server mod sources: " + mod.getKey());
                }
            }
        }
        return selectFiles(availableFiles, modsByFile, allMods, config, checker);
    }

    static Set<String> selectFiles(
            Set<String> availableFiles,
            Map<String, Map<String, String>> modsByFile,
            Map<String, String> allServerMods,
            ServerModpackConfig config,
            CompatibilityChecker checker) throws IOException {
        if (availableFiles == null || modsByFile == null || allServerMods == null || checker == null) {
            throw new IOException("Cannot select server mods from incomplete Forge mod data");
        }
        config.validate();
        if (!availableFiles.containsAll(config.include)) {
            Set<String> missing = new LinkedHashSet<>(config.include);
            missing.removeAll(availableFiles);
            throw new IOException("Configured included mod JAR(s) do not exist: " + missing);
        }

        Set<String> baseline = checkedRejections(checker, allServerMods);
        if (!baseline.isEmpty()) {
            throw new IOException("Forge rejects its own active mod list; automatic mod selection is unsafe: "
                    + baseline);
        }

        Set<String> selected = new LinkedHashSet<>();
        for (Map.Entry<String, Map<String, String>> source : modsByFile.entrySet()) {
            if (!availableFiles.contains(source.getKey())) {
                throw new IOException("Forge mod source is not an available server JAR: " + source.getKey());
            }
            if (source.getValue().isEmpty()) {
                continue;
            }
            Map<String, String> clientMods = new LinkedHashMap<>(allServerMods);
            for (String modId : source.getValue().keySet()) {
                clientMods.remove(modId);
            }
            if (!baseline.equals(checkedRejections(checker, clientMods))) {
                selected.add(source.getKey());
            }
        }

        selected.addAll(config.include);
        selected.removeAll(config.exclude);
        return Collections.unmodifiableSet(selected);
    }

    private static Set<String> checkedRejections(CompatibilityChecker checker, Map<String, String> mods)
            throws IOException {
        try {
            Set<String> rejections = checker.rejectedMods(Collections.unmodifiableMap(mods));
            if (rejections == null) {
                throw new IOException("Forge compatibility checks returned no result");
            }
            return new LinkedHashSet<>(rejections);
        } catch (RuntimeException e) {
            throw new IOException("Forge compatibility checks failed; refusing to publish mod files", e);
        }
    }

    interface CompatibilityChecker {
        Set<String> rejectedMods(Map<String, String> clientMods);
    }

    /**
     * Determines, for a connecting client's mod list, which server JAR files the client
     * still needs. Uses the very same compatibility checks that the FML handshake applies
     * (NetworkModHolder.checkCompatible via NetworkRegistry.INSTANCE.registry()): a JAR is
     * required whenever removing its mods from the client's list changes the set of mods
     * the server rejects. Mod files are resolved through ModContainer.getSource().
     */
    public static Set<String> selectRequiredJarsForClient(
            Path modsDirectory,
            ServerModpackConfig config,
            Map<String, String> clientMods) throws IOException {
        config.validate();
        if (clientMods == null) {
            throw new IOException("Cannot select mods for an unknown client mod list");
        }

        Path root = modsDirectory.toRealPath();
        Set<String> availableFiles = new LinkedHashSet<>();
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(root)) {
            for (Path entry : entries) {
                String name = entry.getFileName().toString();
                if (!Files.isSymbolicLink(entry) && Files.isRegularFile(entry, LinkOption.NOFOLLOW_LINKS)
                        && name.toLowerCase(java.util.Locale.ROOT).endsWith(".jar")
                        && !name.toLowerCase(java.util.Locale.ROOT).startsWith("automodpack")) {
                    availableFiles.add(name);
                }
            }
        }

        // Association mod -> fichier via ModContainer.getSource(), identique au scan de démarrage.
        Map<String, Map<String, String>> modsByFile = new LinkedHashMap<>();
        Map<String, String> allServerMods = new LinkedHashMap<>();
        Map<String, String> sourceByModId = new LinkedHashMap<>();
        for (ModContainer container : Loader.instance().getActiveModList()) {
            String modId = container.getModId();
            allServerMods.put(modId, container.getVersion());
            if (container.getSource() == null) {
                continue;
            }

            Path source;
            try {
                source = container.getSource().toPath().toRealPath();
            } catch (IOException e) {
                continue;
            }
            if (!root.equals(source.getParent())) {
                continue;
            }
            String fileName = source.getFileName().toString();
            if (!availableFiles.contains(fileName)) {
                continue;
            }
            String previousSource = sourceByModId.put(modId, fileName);
            if (previousSource != null && !previousSource.equals(fileName)) {
                throw new IOException("Forge reports mod " + modId + " from multiple JAR files");
            }
            modsByFile.computeIfAbsent(fileName, ignored -> new LinkedHashMap<>())
                    .put(modId, container.getVersion());
        }

        CompatibilityChecker checker = rejectedClientMods -> {
            Set<String> rejected = new LinkedHashSet<>();
            for (Map.Entry<ModContainer, NetworkModHolder> entry
                    : NetworkRegistry.INSTANCE.registry().entrySet()) {
                if (entry.getValue().checkCompatible(rejectedClientMods, Side.CLIENT) != null) {
                    rejected.add(entry.getKey().getModId());
                }
            }
            return rejected;
        };

        Set<String> serverBaseline = checkedRejections(checker, allServerMods);
        Set<String> clientRejections = checkedRejections(checker, clientMods);
        Set<String> required = new LinkedHashSet<>();
        if (!serverBaseline.equals(clientRejections)) {
            // The client is missing or mismatches at least one server-checked mod:
            // fall back to sending every server JAR the checks depend on.
            for (Map.Entry<String, Map<String, String>> source : modsByFile.entrySet()) {
                Map<String, String> withoutJar = new LinkedHashMap<>(allServerMods);
                withoutJar.keySet().removeAll(source.getValue().keySet());
                if (!serverBaseline.equals(checkedRejections(checker, withoutJar))) {
                    required.add(source.getKey());
                }
            }
        }

        Set<String> selected = new LinkedHashSet<>();
        selected.addAll(required);
        selected.addAll(config.include);
        selected.removeAll(config.exclude);
        return Collections.unmodifiableSet(selected);
    }
}