package pl.skidam.automodpack_core.utils;

import pl.skidam.automodpack_core.GlobalVariables;
import pl.skidam.automodpack_core.config.Jsons;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Optional;
import java.util.Set;

public class CustomFileUtils {

    public static class CopyFileVisitor extends SimpleFileVisitor<Path> {
        private final Path targetPath;
        private final Path sourcePath;

        public CopyFileVisitor(Path targetPath) {
            this.targetPath = targetPath;
            this.sourcePath = null;
        }

        public CopyFileVisitor(Path targetPath, Path sourcePath) {
            this.targetPath = targetPath;
            this.sourcePath = sourcePath;
        }

        @Override
        public FileVisitResult preVisitDirectory(final Path dir, final BasicFileAttributes attrs) throws IOException {
            Path target = targetPath;
            if (sourcePath != null) {
                target = targetPath.resolve(sourcePath.relativize(dir));
            }
            Files.createDirectories(target);
            return FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult visitFile(final Path file, final BasicFileAttributes attrs) throws IOException {
            Path target = targetPath;
            if (sourcePath != null) {
                target = targetPath.resolve(sourcePath.relativize(file));
            }
            Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
            return FileVisitResult.CONTINUE;
        }
    }

    public static String formatPath(Path file) {
        return formatPath(file, null);
    }

    public static String formatPath(Path file, Path selectedModpackDir) {
        String modpackFile = file.toString();
        Path hostModpackDir = selectedModpackDir != null ? selectedModpackDir : Paths.get(GlobalVariables.config.hostContentModpackDir);
        
        if (modpackFile.startsWith(hostModpackDir.toString())) {
            modpackFile = modpackFile.substring(hostModpackDir.toString().length());
        }

        if (!modpackFile.startsWith("/")) {
            modpackFile = "/" + modpackFile;
        }

        return modpackFile.replace("\\", "/");
    }

    public static Optional<String> getHash(Path file, String algorithm) {
        try {
            MessageDigest digest = MessageDigest.getInstance(algorithm.equals("murmur") ? "SHA-256" : algorithm);
            InputStream fis = Files.newInputStream(file);
            byte[] buffer = new byte[8192];
            int read;
            while ((read = fis.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
            byte[] hash = digest.digest();
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return Optional.of(hexString.toString());
        } catch (NoSuchAlgorithmException | IOException e) {
            GlobalVariables.LOGGER.error("Error while getting hash", e);
            return Optional.empty();
        }
    }

    public static void forceDelete(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            GlobalVariables.LOGGER.error("Error while deleting file", e);
        }
    }

    public static void deleteDummyFiles(Path directory, Set<Jsons.ModpackContentItem> ignoreList) {
        try {
            Files.walk(directory).forEach(path -> {
                if (Files.isDirectory(path)) return;
                if (shouldIgnore(path, ignoreList)) return;
                try {
                    Files.delete(path);
                } catch (IOException e) {
                    GlobalVariables.LOGGER.error("Error while deleting file", e);
                }
            });
        } catch (IOException e) {
            GlobalVariables.LOGGER.error("Error while walking through directory", e);
        }
    }

    private static boolean shouldIgnore(Path file, Set<Jsons.ModpackContentItem> ignoreList) {
        String formattedPath = formatPath(file);
        for (Jsons.ModpackContentItem item : ignoreList) {
            if (item.file.equals(formattedPath)) {
                return true;
            }
        }
        return false;
    }
}
