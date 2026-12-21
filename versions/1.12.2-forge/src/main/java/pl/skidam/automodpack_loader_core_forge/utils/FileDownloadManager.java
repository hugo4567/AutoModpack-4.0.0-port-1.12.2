package pl.skidam.automodpack_loader_core_forge.utils;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;

/**
 * Gestionnaire de téléchargement multithread pour AutoModpack
 */
public class FileDownloadManager {

    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");
    private static final int TIMEOUT = 30000; // 30 secondes
    private static final int MAX_RETRIES = 3;

    private final ExecutorService executor;
    private final long totalBytes;
    private long downloadedBytes = 0;
    private final Map<Path, DownloadTask> tasks = new HashMap<>();
    private final List<Runnable> progressListeners = new ArrayList<>();

    public FileDownloadManager(long totalBytes) {
        this.totalBytes = totalBytes;
        this.executor = Executors.newFixedThreadPool(4); // 4 threads simultanés
    }

    /**
     * Télécharge un fichier
     */
    public void downloadFile(Path destination, String url, String expectedSha1, Runnable onSuccess,
            Runnable onFailure) {
        downloadFile(destination, url, expectedSha1, Collections.<String, String>emptyMap(), onSuccess, onFailure);
    }

    public void downloadFile(Path destination, String url, String expectedSha1,
            Map<String, String> requestHeaders, Runnable onSuccess, Runnable onFailure) {
        downloadFile(destination, Collections.singletonList(url), expectedSha1, requestHeaders, onSuccess, onFailure);
    }

    /**
     * Télécharge un fichier depuis une liste d'URLs (fallback)
     */
    public void downloadFile(Path destination, List<String> urls, String expectedSha1, Runnable onSuccess,
            Runnable onFailure) {
        downloadFile(destination, urls, expectedSha1, Collections.<String, String>emptyMap(), onSuccess, onFailure);
    }

    public void downloadFile(Path destination, List<String> urls, String expectedSha1,
            Map<String, String> requestHeaders, Runnable onSuccess, Runnable onFailure) {
        DownloadTask task = new DownloadTask(destination, urls, expectedSha1, requestHeaders, onSuccess, onFailure);
        tasks.put(destination, task);
        executor.submit(task);
    }

    /**
     * Attend que tous les téléchargements se terminent
     */
    public void waitAll() {
        try {
            executor.shutdown();
            executor.awaitTermination(Long.MAX_VALUE, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            LOGGER.error("Download wait interrupted", e);
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Arrête tous les téléchargements
     */
    public void cancel() {
        executor.shutdownNow();
    }

    /**
     * Ajoute un listener de progrès
     */
    public void addProgressListener(Runnable listener) {
        progressListeners.add(listener);
    }

    private void notifyProgress() {
        for (Runnable listener : progressListeners) {
            try {
                listener.run();
            } catch (Exception e) {
                LOGGER.error("Error in progress listener", e);
            }
        }
    }

    /**
     * Obtient le pourcentage de progression
     */
    public int getProgress() {
        if (totalBytes <= 0)
            return 0;
        return (int) ((downloadedBytes * 100) / totalBytes);
    }

    /**
     * Tâche de téléchargement
     */
    private class DownloadTask implements Runnable {
        private final Path destination;
        private final List<String> urls;
        private final String expectedSha1;
        private final Map<String, String> requestHeaders;
        private final Runnable onSuccess;
        private final Runnable onFailure;

        DownloadTask(Path destination, String url, String expectedSha1, Map<String, String> requestHeaders,
                Runnable onSuccess, Runnable onFailure) {
            this(destination, Collections.singletonList(url), expectedSha1, requestHeaders, onSuccess, onFailure);
        }

        DownloadTask(Path destination, List<String> urls, String expectedSha1, Map<String, String> requestHeaders,
                Runnable onSuccess, Runnable onFailure) {
            this.destination = destination;
            this.urls = urls;
            this.expectedSha1 = expectedSha1;
            this.requestHeaders = new HashMap<>(requestHeaders);
            this.onSuccess = onSuccess;
            this.onFailure = onFailure;
        }

        @Override
        public void run() {
            for (String url : urls) {
                int retries = 0;
                while (retries < MAX_RETRIES) {
                    try {
                        downloadAndVerify(url);
                        if (onSuccess != null) {
                            onSuccess.run();
                        }
                        return;
                    } catch (Exception e) {
                        retries++;
                        LOGGER.warn("Download attempt {} failed for {}: {}", retries, url, e.getMessage());
                    }
                }
            }
            
            LOGGER.error("Failed to download from all provided URLs for {}", destination.getFileName());
            if (onFailure != null) {
                onFailure.run();
            }
        }

        private void downloadAndVerify(String url) throws Exception {
            Path parent = destination.getParent();
            if (parent == null) {
                throw new IOException("Destination has no parent directory: " + destination);
            }
            Files.createDirectories(parent);
            Path temporaryFile = destination.resolveSibling(destination.getFileName().toString() + ".part");

            URL urlObj = new URL(url);
            HttpURLConnection conn = (HttpURLConnection) urlObj.openConnection();
            conn.setConnectTimeout(TIMEOUT);
            conn.setReadTimeout(TIMEOUT);
            conn.setRequestProperty("User-Agent", "AutoModpack/1.0");
            for (Map.Entry<String, String> header : requestHeaders.entrySet()) {
                conn.setRequestProperty(header.getKey(), header.getValue());
            }

            boolean completed = false;
            try {
                int responseCode = conn.getResponseCode();
                if (responseCode != HttpURLConnection.HTTP_OK) {
                    throw new IOException("Download returned HTTP " + responseCode + " for " + url);
                }

                long fileBytesDownloaded = 0;
                try (InputStream is = conn.getInputStream();
                        OutputStream output = Files.newOutputStream(temporaryFile)) {
                    byte[] buffer = new byte[8192];
                    int bytesRead;
                    while ((bytesRead = is.read(buffer)) != -1) {
                        output.write(buffer, 0, bytesRead);
                        fileBytesDownloaded += bytesRead;
                        synchronized (FileDownloadManager.this) {
                            downloadedBytes += bytesRead;
                        }
                        notifyProgress();
                    }
                }

                // Vérifier le SHA1 si fourni
                if (expectedSha1 != null && !expectedSha1.isEmpty()) {
                    String fileSha1 = calculateSha1(temporaryFile);
                    if (!fileSha1.equalsIgnoreCase(expectedSha1)) {
                        throw new IOException("SHA1 mismatch for " + destination +
                                ". Expected: " + expectedSha1 + ", Got: " + fileSha1);
                    }
                }

                try {
                    Files.move(temporaryFile, destination, StandardCopyOption.REPLACE_EXISTING,
                            StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temporaryFile, destination, StandardCopyOption.REPLACE_EXISTING);
                }
                completed = true;
                LOGGER.info("Downloaded {} ({} bytes)", destination.getFileName(), fileBytesDownloaded);
            } finally {
                conn.disconnect();
                if (!completed) {
                    Files.deleteIfExists(temporaryFile);
                }
            }
        }

        private String calculateSha1(Path file) throws Exception {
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

        private String bytesToHex(byte[] bytes) {
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        }
    }
}
