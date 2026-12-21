package pl.skidam.automodpack_loader_core_forge.server;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import pl.skidam.automodpack_loader_core_forge.AutoModpackForgeMod;
import pl.skidam.automodpack_loader_core_forge.config.ConfigManager;
import pl.skidam.automodpack_loader_core_forge.client.ModpackUtils;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.CodeSource;
import java.util.Locale;
import java.util.Map;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/** Serves the server's mod JARs to AutoModpack clients. */
public final class ServerModpackHttpServer {

    public static final String DEFAULT_MODPACK_NAME = "server";

    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");
    private static final Gson GSON = new Gson();

    private final Path modsDirectory;
    private final String modpackName;
    private final Set<String> selectedMods;
    private HttpServer server;
    private ExecutorService executor;

    /**
     * Enables per-connection filtering: when a client sends its FML handshake mod list,
     * only the JARs that client actually needs are served (and listed in the manifest).
     */
    private volatile boolean handshakeAware;

    /**
     * Per-client JAR selections keyed by client IP address. Two clients connecting at
     * the same time no longer overwrite each other's selection: each handshake stores
     * its own entry and each HTTP request resolves the selection for its source IP.
     */
    private final ClientSelectionStore clientSelections = new ClientSelectionStore();

    public ServerModpackHttpServer(Path modsDirectory, String modpackName, Set<String> selectedMods) {
        if (modpackName == null || !modpackName.matches("[A-Za-z0-9._-]+")
                || ".".equals(modpackName) || "..".equals(modpackName)) {
            throw new IllegalArgumentException("Invalid modpack name");
        }
        if (selectedMods == null) {
            throw new IllegalArgumentException("Selected mods must not be null");
        }
        this.modsDirectory = modsDirectory.toAbsolutePath().normalize();
        this.modpackName = modpackName;
        this.selectedMods = Collections.unmodifiableSet(new HashSet<>(selectedMods));
    }

    public synchronized void start(int port) throws IOException {
        if (server != null) {
            return;
        }

        Files.createDirectories(modsDirectory);
        HttpServer httpServer = HttpServer.create(new InetSocketAddress(port), 0);
        executor = Executors.newCachedThreadPool(new ThreadFactory() {
            private int threadNumber;

            @Override
            public synchronized Thread newThread(Runnable runnable) {
                Thread thread = new Thread(runnable, "AutoModpack-HTTP-" + ++threadNumber);
                thread.setDaemon(true);
                return thread;
            }
        });
        httpServer.createContext("/", this::handleRequest);
        httpServer.setExecutor(executor);
        httpServer.start();
        server = httpServer;
        LOGGER.info("AutoModpack server file service listening on port {}", getPort());
    }

    public synchronized int getPort() {
        if (server == null) {
            throw new IllegalStateException("Server file service is not running");
        }
        return server.getAddress().getPort();
    }

    public synchronized void setHandshakeAware(boolean handshakeAware) {
        this.handshakeAware = handshakeAware;
        if (!handshakeAware) {
            clientSelections.clear();
        }
    }

    /**
     * Serves only the JAR files required by a specific client, identified by its FML
     * handshake mod list. Called from the handshake hook before Forge kicks the client.
     *
     * @param clientKey stable identifier of the connecting client (its IP address), so
     *                  concurrent clients keep independent selections instead of
     *                  overwriting a single shared one
     */
    public synchronized void prepareForClient(String clientKey, Map<String, String> clientMods) {
        if (!handshakeAware || clientKey == null) {
            return;
        }
        try {
            Set<String> required = ServerModpackSelector.selectRequiredJarsForClient(
                    modsDirectory, ServerModpackConfig.load(
                            modsDirectory.getParent().resolve("config/automodpack/server-modpack.json")),
                    clientMods);
            LOGGER.info("AutoModpack will synchronize {} JAR(s) with the connecting client {} ({} client mods)",
                    required.size(), clientKey, clientMods.size());
            clientSelections.put(clientKey, required);
        } catch (Exception e) {
            LOGGER.warn("Could not select client-specific JARs for {}; serving the preselected set instead",
                    clientKey, e);
            clientSelections.put(clientKey, selectedMods);
        }
    }

    /**
     * JARs currently servable to the given client: its own per-client selection when
     * filtering and known, else the preselection.
     */
    private Set<String> currentSelectedMods(String clientKey) {
        if (handshakeAware && clientKey != null) {
            Set<String> active = clientSelections.get(clientKey);
            if (active != null) {
                return active;
            }
        }
        return selectedMods;
    }

    /** Stable per-client key from the HTTP connection source address (IP only). */
    private static String clientKeyOf(HttpExchange exchange) {
        java.net.SocketAddress remote = exchange.getRemoteAddress();
        if (remote instanceof InetSocketAddress) {
            java.net.InetAddress address = ((InetSocketAddress) remote).getAddress();
            if (address != null) {
                return address.getHostAddress();
            }
        }
        return remote == null ? null : remote.toString();
    }

    public synchronized void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }

    private void handleRequest(HttpExchange exchange) throws IOException {
        try {
            if (!"GET".equals(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, new byte[0], "text/plain; charset=UTF-8");
                return;
            }

            String clientKey = clientKeyOf(exchange);
            String[] segments = exchange.getRequestURI().getRawPath().split("/", -1);
            if (segments.length == 3 && "modpack".equals(segments[1])
                    && modpackName.equals(decodeSegment(segments[2]))) {
                sendManifest(exchange, clientKey);
                return;
            }

            if (segments.length == 5 && "file".equals(segments[1])
                    && modpackName.equals(decodeSegment(segments[2]))
                    && "mods".equals(decodeSegment(segments[3]))) {
                sendModFile(exchange, decodeSegment(segments[4]), clientKey);
                return;
            }

            sendResponse(exchange, 404, new byte[0], "text/plain; charset=UTF-8");
        } catch (IllegalArgumentException e) {
            sendResponse(exchange, 404, new byte[0], "text/plain; charset=UTF-8");
        } catch (Exception e) {
            LOGGER.warn("Failed to serve AutoModpack request {}", exchange.getRequestURI(), e);
            sendResponse(exchange, 500, new byte[0], "text/plain; charset=UTF-8");
        } finally {
            exchange.close();
        }
    }

    private void sendManifest(HttpExchange exchange, String clientKey) throws IOException {
        ConfigManager.ServerModpackContent content = new ConfigManager.ServerModpackContent();
        content.modpackName = modpackName;

        Path root = modsDirectory.toRealPath();
        Set<String> servable = currentSelectedMods(clientKey);
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(root)) {
            for (Path entry : entries) {
                String fileName = entry.getFileName().toString();
                if (!servable.contains(fileName) || !isServableMod(entry, root, servable)) {
                    continue;
                }

                ConfigManager.ServerModpackFile file = new ConfigManager.ServerModpackFile();
                file.file = "/mods/" + fileName;
                file.sha1 = ModpackUtils.calculateSha1(entry);
                file.size = Long.toString(Files.size(entry));
                file.type = "mod";
                content.list.add(file);
            }
        }

        byte[] manifest = GSON.toJson(content).getBytes(StandardCharsets.UTF_8);
        sendResponse(exchange, 200, manifest, "application/json; charset=UTF-8");
    }

    private void sendModFile(HttpExchange exchange, String fileName, String clientKey) throws IOException {
        if (fileName.isEmpty() || fileName.contains("/") || fileName.contains("\\")
                || ".".equals(fileName) || "..".equals(fileName)
                || !fileName.toLowerCase(Locale.ROOT).endsWith(".jar")) {
            sendResponse(exchange, 404, new byte[0], "text/plain; charset=UTF-8");
            return;
        }

        Path root = modsDirectory.toRealPath();
        Path candidate = root.resolve(fileName).normalize();
        Set<String> servable = currentSelectedMods(clientKey);
        if (!servable.contains(fileName) || !candidate.getParent().equals(root)
                || !isServableMod(candidate, root, servable)) {
            sendResponse(exchange, 404, new byte[0], "text/plain; charset=UTF-8");
            return;
        }

        long length = Files.size(candidate);
        exchange.getResponseHeaders().set("Content-Type", "application/java-archive");
        exchange.sendResponseHeaders(200, length);
        try (OutputStream output = exchange.getResponseBody()) {
            Files.copy(candidate, output);
        }
    }

    private boolean isServableMod(Path candidate, Path root, Set<String> servable) throws IOException {
        if (Files.isSymbolicLink(candidate) || !Files.isRegularFile(candidate, LinkOption.NOFOLLOW_LINKS)
                || !candidate.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar")
                || !servable.contains(candidate.getFileName().toString())) {
            return false;
        }

        Path realFile = candidate.toRealPath();
        if (!realFile.startsWith(root) || isAutoModpackJar(realFile)) {
            return false;
        }
        return true;
    }

    private boolean isAutoModpackJar(Path candidate) {
        String fileName = candidate.getFileName().toString().toLowerCase(Locale.ROOT);
        if (fileName.startsWith("automodpack")) {
            return true;
        }

        try {
            CodeSource codeSource = AutoModpackForgeMod.class.getProtectionDomain().getCodeSource();
            if (codeSource == null || codeSource.getLocation() == null) {
                return false;
            }
            Path loadedJar = Paths.get(codeSource.getLocation().toURI());
            return Files.isRegularFile(loadedJar) && Files.isSameFile(candidate, loadedJar);
        } catch (Exception ignored) {
            return false;
        }
    }

    private static String decodeSegment(String segment) {
        try {
            String decoded = URLDecoder.decode(segment, "UTF-8");
            if (decoded.contains("/") || decoded.contains("\\") || decoded.isEmpty()) {
                throw new IllegalArgumentException("Invalid URL path segment");
            }
            return decoded;
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException("UTF-8 is not available", e);
        }
    }

    private static void sendResponse(HttpExchange exchange, int status, byte[] body, String contentType)
            throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
        if (body.length > 0) {
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(body);
            }
        }
    }
}
