package pl.skidam.automodpack_core;

import pl.skidam.automodpack_core.config.ConfigTools;
import pl.skidam.automodpack_core.config.Jsons;
import pl.skidam.automodpack_core.modpack.Modpack;
import pl.skidam.automodpack_core.netty.HttpServer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class Server {

    public static void main(String[] args) {
        GlobalVariables.isServer = true;

        // Initialize logger
        GlobalVariables.LOGGER.info("Starting AutoModpack Server...");

        // Load config
        ConfigTools.loadConfig();

        // Create modpack directory
        Path cwd = Paths.get(System.getProperty("user.dir"));
        Path modpackDir = cwd.resolve(GlobalVariables.config.selectedModpackDir);

        try {
            Files.createDirectories(modpackDir);
        } catch (IOException e) {
            GlobalVariables.LOGGER.error("Failed to create modpack directory", e);
            return;
        }

        // Initialize modpack
        GlobalVariables.modpack = new Modpack();

        // Generate content for each available modpack
        GlobalVariables.modpack.modpacks.values().forEach(content -> content.generate());

        // Start HTTP server
        HttpServer httpServer = new HttpServer();
        try {
            httpServer.start();
        } catch (Exception e) {
            GlobalVariables.LOGGER.error("Failed to start HTTP server", e);
            return;
        }

        // Add shutdown hook
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            GlobalVariables.LOGGER.info("Shutting down AutoModpack Server...");
            try {
                httpServer.stop();
            } catch (Exception e) {
                GlobalVariables.LOGGER.error("Failed to stop HTTP server", e);
            }
        }));

        // Keep server running
        try {
            Thread.currentThread().join();
        } catch (InterruptedException e) {
            GlobalVariables.LOGGER.error("Server interrupted", e);
        }
    }
}
