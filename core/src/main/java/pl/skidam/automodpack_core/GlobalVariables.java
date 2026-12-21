package pl.skidam.automodpack_core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import pl.skidam.automodpack_core.config.Jsons;
import pl.skidam.automodpack_core.loader.LoaderService;
import pl.skidam.automodpack_core.modpack.Modpack;
import pl.skidam.automodpack_core.utils.WildCards;

import java.nio.file.Path;
import java.nio.file.Paths;

public class GlobalVariables {
    public static final Logger LOGGER = LogManager.getLogger("AutoModpack");
    public static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final String MOD_ID = "automodpack";
    public static final String AM_VERSION = "4.0.0-beta13";
    public static final String MC_VERSION = "1.12.2";
    public static final String LOADER_VERSION = "2.3.4";
    public static final String LOADER = "forge";
    public static final boolean DEBUG = Boolean.getBoolean("automodpack.debug");

    public static LoaderService loaderService;
    public static LoaderService LOADER_MANAGER;
    public static Jsons.Config config;
    public static Jsons.Config serverConfig;
    public static Jsons.Config clientConfig;
    public static Jsons.ModpackContent modpackContent;
    public static WildCards SYNCED_FILES_CARDS;
    public static WildCards ALLOW_EDITS_IN_FILES_CARDS;
    public static Modpack modpack;
    public static boolean isServer = false;
    public static boolean isClient = false;
    public static boolean isDev = false;
    public static boolean isModpackLoaded = false;
    public static boolean isModpackSynced = false;
    public static boolean isModpackSyncing = false;
    public static boolean isModpackSyncingFailed = false;
    public static final Path automodpackDir = Paths.get("automodpack");
    public static final Path serverConfigFile = automodpackDir.resolve("server-config.json");
    public static final Path serverCoreConfigFile = automodpackDir.resolve("server-core-config.json");
    public static final Path hostModpackContentFile = automodpackDir.resolve("modpack-content.json");
}
