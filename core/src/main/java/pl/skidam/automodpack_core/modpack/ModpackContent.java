package pl.skidam.automodpack_core.modpack;

import pl.skidam.automodpack_core.GlobalVariables;
import pl.skidam.automodpack_core.config.Jsons;
import pl.skidam.automodpack_core.utils.CustomFileUtils;
import pl.skidam.automodpack_core.utils.ModpackContentTools;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class ModpackContent {

    private final String modpackName;
    private final Path modpackPath;
    private final Path cwd;
    private final List<String> syncedFiles;
    private final List<String> allowEditsInFiles;
    public final Set<Jsons.ModpackContentItem> list = Collections.synchronizedSet(new LinkedHashSet<>());

    public ModpackContent(String modpackName, Path modpackPath, Path cwd, List<String> syncedFiles, List<String> allowEditsInFiles) {
        this.modpackName = modpackName;
        this.modpackPath = modpackPath;
        this.cwd = cwd;
        this.syncedFiles = syncedFiles;
        this.allowEditsInFiles = allowEditsInFiles;
    }

    public Path getModpackPath() {
        return modpackPath;
    }

    public void generate() {
        Path root = cwd.toAbsolutePath().normalize();
        Path outputDirectory = modpackPath == null ? null : modpackPath.toAbsolutePath().normalize();
        Path configuredContentDirectory = configuredContentDirectory(root);

        try (Stream<Path> paths = Files.walk(root)) {
            List<Path> files = paths
                .filter(Files::isRegularFile)
                .filter(path -> !isInside(path, outputDirectory))
                .filter(path -> !isInside(path, configuredContentDirectory))
                .sorted(Comparator.naturalOrder())
                .collect(Collectors.toList());

            list.clear();
            for (Path file : files) {
                Path relativePath = root.relativize(file);
                String formattedPath = "/" + relativePath.toString().replace('\\', '/');
                if (!matchesPatterns(relativePath, syncedFiles, true)) {
                    continue;
                }

                if (outputDirectory != null) {
                    Path target = outputDirectory.resolve(relativePath).normalize();
                    Files.createDirectories(target.getParent());
                    Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
                }

                Jsons.ModpackContentItem item = new Jsons.ModpackContentItem();
                item.file = formattedPath;
                item.size = Long.toString(Files.size(file));
                item.type = ModpackContentTools.getFileType(formattedPath);
                item.editable = matchesPatterns(relativePath, allowEditsInFiles, false);
                item.sha1 = CustomFileUtils.getHash(file, "SHA-1")
                    .orElseThrow(() -> new IllegalStateException("Could not calculate SHA-1 for " + file));
                list.add(item);
            }

            if (modpackPath != null) {
                save();
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to generate modpack content for " + modpackName, e);
        }
    }

    public void save() {
        if (modpackPath == null) {
            throw new IllegalStateException("Cannot save modpack content without a modpack directory");
        }

        Jsons.ModpackContentFields content = new Jsons.ModpackContentFields();
        content.modpackName = modpackName;
        synchronized (list) {
            content.list = new ArrayList<>(list);
        }

        Path contentFile = modpackPath.resolve("modpack-content.json");
        try {
            Files.createDirectories(contentFile.getParent());
            Files.write(
                contentFile,
                GlobalVariables.GSON.toJson(content).getBytes(StandardCharsets.UTF_8),
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING
            );
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to save modpack content to " + contentFile, e);
        }
    }

    private Path configuredContentDirectory(Path root) {
        if (GlobalVariables.config == null || GlobalVariables.config.hostContentModpackDir == null) {
            return null;
        }

        Path configuredPath = Paths.get(GlobalVariables.config.hostContentModpackDir);
        return (configuredPath.isAbsolute() ? configuredPath : root.resolve(configuredPath)).toAbsolutePath().normalize();
    }

    private static boolean isInside(Path file, Path directory) {
        return directory != null && file.toAbsolutePath().normalize().startsWith(directory);
    }

    private static boolean matchesPatterns(Path relativePath, List<String> patterns, boolean defaultMatch) {
        if (patterns == null || patterns.isEmpty()) {
            return defaultMatch;
        }

        boolean hasInclude = patterns.stream().anyMatch(pattern -> pattern != null && !pattern.trim().isEmpty() && !pattern.startsWith("!"));
        boolean matches = hasInclude ? false : defaultMatch;
        for (String configuredPattern : patterns) {
            if (configuredPattern == null || configuredPattern.isEmpty()) {
                continue;
            }

            boolean excluded = configuredPattern.startsWith("!");
            String pattern = excluded ? configuredPattern.substring(1) : configuredPattern;
            while (pattern.startsWith("/")) {
                pattern = pattern.substring(1);
            }

            PathMatcher matcher = FileSystems.getDefault().getPathMatcher("glob:" + pattern);
            if (matcher.matches(relativePath)) {
                matches = !excluded;
            }
        }
        return matches;
    }
}
