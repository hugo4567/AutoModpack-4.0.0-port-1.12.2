package pl.skidam.automodpack_loader_core_forge.updater;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;

/**
 * Gestionnaire de mise à jour automatique d'AutoModpack
 */
public class SelfUpdater {

    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");
    private static final String MODRINTH_API = "https://api.modrinth.com/v2/project/automodpack/version";
    private static final int TIMEOUT = 30000;

    /**
     * Vérifie s'il y a une nouvelle version d'AutoModpack
     */
    public static String getLatestVersion() {
        try {
            LOGGER.info("Checking for AutoModpack updates...");

            HttpURLConnection conn = (HttpURLConnection) new URL(MODRINTH_API).openConnection();
            conn.setConnectTimeout(TIMEOUT);
            conn.setReadTimeout(TIMEOUT);
            conn.setRequestProperty("User-Agent", "AutoModpack/1.0");

            if (conn.getResponseCode() != 200) {
                LOGGER.warn("Failed to check updates: HTTP {}", conn.getResponseCode());
                return null;
            }

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }

                // Parse JSON pour obtenir la dernière version (simple parsing)
                String jsonStr = response.toString();
                if (jsonStr.contains("\"version_number\"")) {
                    int start = jsonStr.indexOf("\"version_number\":\"") + 19;
                    int end = jsonStr.indexOf("\"", start);
                    if (end > start) {
                        String version = jsonStr.substring(start, end);
                        LOGGER.info("Latest version available: {}", version);
                        return version;
                    }
                }
            } finally {
                conn.disconnect();
            }
        } catch (Exception e) {
            LOGGER.warn("Error checking for updates: {}", e.getMessage());
        }
        return null;
    }

    /**
     * Compare deux versions
     */
    public static boolean isNewer(String currentVersion, String newVersion) {
        try {
            String[] current = currentVersion.split("\\.");
            String[] newer = newVersion.split("\\.");

            for (int i = 0; i < Math.max(current.length, newer.length); i++) {
                int curNum = i < current.length ? Integer.parseInt(current[i]) : 0;
                int newNum = i < newer.length ? Integer.parseInt(newer[i]) : 0;

                if (newNum > curNum) {
                    return true;
                } else if (newNum < curNum) {
                    return false;
                }
            }
            return false;
        } catch (Exception e) {
            LOGGER.warn("Error comparing versions", e);
            return false;
        }
    }

    /**
     * Télécharge une nouvelle version d'AutoModpack
     */
    public static boolean downloadUpdate(String downloadUrl, Path targetFile) {
        try {
            LOGGER.info("Downloading AutoModpack update from: {}", downloadUrl);

            Files.createDirectories(targetFile.getParent());

            HttpURLConnection conn = (HttpURLConnection) new URL(downloadUrl).openConnection();
            conn.setConnectTimeout(TIMEOUT);
            conn.setReadTimeout(TIMEOUT);
            conn.setRequestProperty("User-Agent", "AutoModpack/1.0");

            if (conn.getResponseCode() != 200) {
                LOGGER.error("Failed to download update: HTTP {}", conn.getResponseCode());
                return false;
            }

            try (InputStream is = conn.getInputStream();
                    FileOutputStream fos = new FileOutputStream(targetFile.toFile())) {

                byte[] buffer = new byte[8192];
                int bytesRead;
                long totalBytes = 0;

                while ((bytesRead = is.read(buffer)) != -1) {
                    fos.write(buffer, 0, bytesRead);
                    totalBytes += bytesRead;
                }

                LOGGER.info("Downloaded {} bytes", totalBytes);
                return true;
            } finally {
                conn.disconnect();
            }
        } catch (Exception e) {
            LOGGER.error("Error downloading update: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Remplace le JAR d'AutoModpack
     */
    public static boolean installUpdate(Path newJar, Path targetJar) {
        try {
            LOGGER.info("Installing AutoModpack update...");

            // Créer une sauvegarde de l'ancien JAR
            Path backupJar = targetJar.resolveSibling(targetJar.getFileName() + ".backup");
            if (Files.exists(targetJar)) {
                Files.copy(targetJar, backupJar, StandardCopyOption.REPLACE_EXISTING);
                LOGGER.info("Backup created at: {}", backupJar);
            }

            // Remplacer le JAR
            Files.move(newJar, targetJar, StandardCopyOption.REPLACE_EXISTING);
            LOGGER.info("AutoModpack updated successfully!");

            return true;
        } catch (Exception e) {
            LOGGER.error("Error installing update: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Vérifie l'intégrité du fichier avec SHA1
     */
    public static boolean verifySha1(Path file, String expectedSha1) {
        try {
            String fileSha1 = calculateSha1(file);
            if (!fileSha1.equalsIgnoreCase(expectedSha1)) {
                LOGGER.error("SHA1 mismatch! Expected: {}, Got: {}", expectedSha1, fileSha1);
                return false;
            }
            LOGGER.info("SHA1 verification passed");
            return true;
        } catch (Exception e) {
            LOGGER.error("Error verifying SHA1: {}", e.getMessage());
            return false;
        }
    }

    private static String calculateSha1(Path file) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-1");
        try (FileInputStream fis = new FileInputStream(file.toFile())) {
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = fis.read(buffer)) != -1) {
                md.update(buffer, 0, bytesRead);
            }
        }
        return bytesToHex(md.digest());
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
