package pl.skidam.automodpack_core.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Jsons {
    public static class Config {
        public String hostIp = "localhost";
        public int hostPort = 25566;
        public String hostContentModpackDir = "automodpack/modpack";
        public String selectedModpackDir = "automodpack/modpack";
        public List<String> syncedFiles = Arrays.asList(
            "/mods/*.jar",
            "!/mods/iDontWantThisModInModpack.jar",
            "!/config/andThisConfigToo.json",
            "!/mods/andAllTheseMods-*.jar",
            "!/mods/server-*.jar"
        );
        public List<String> allowEditsInFiles = Arrays.asList(
            "/options.txt",
            "/config/*",
            "!/config/excludeThisFile"
        );
        public boolean autoSync = true;
        public boolean autoSyncOnJoin = true;
        public boolean autoSyncOnStart = true;
        public boolean autoSyncOnModsChange = true;
        public boolean autoSyncOnConfigChange = true;
        public boolean autoSyncOnShadersChange = true;
        public boolean autoSyncOnResourcePacksChange = true;
        public boolean autoSyncOnOptionsChange = true;
        public boolean autoSyncOnWorldChange = true;
        public boolean autoSyncOnServerChange = true;
        public boolean autoSyncOnClientChange = true;
        public boolean autoSyncOnModpackChange = true;
        public boolean autoSyncOnModpackContentChange = true;
        public boolean autoSyncOnModpackDirChange = true;
        public boolean autoSyncOnModpackFileChange = true;
        public boolean autoSyncOnModpackConfigChange = true;
        public boolean autoSyncOnModpackModsChange = true;
        public boolean autoSyncOnModpackShadersChange = true;
        public boolean autoSyncOnModpackResourcePacksChange = true;
        public boolean autoSyncOnModpackOptionsChange = true;
        public boolean autoSyncOnModpackWorldChange = true;
        public boolean autoSyncOnModpackServerChange = true;
        public boolean autoSyncOnModpackClientChange = true;
    }

    public static class ModpackContent {
        public List<ModpackContentItem> list = new ArrayList<>();
        public String name = "";
        public String version = "";
        public String description = "";
        public String author = "";
        public String url = "";
        public String icon = "";
        public String banner = "";
        public String screenshot = "";
        public String license = "";
        public String credits = "";
        public String changelog = "";
        public String notes = "";
        public String tags = "";
        public String category = "";
        public String type = "";
        public String status = "";
        public String visibility = "";
        public String rating = "";
        public String downloads = "";
        public String views = "";
        public String created = "";
        public String updated = "";
        public String released = "";
        public String lastPlayed = "";
        public String playTime = "";
        public String installed = "";
        public String installedVersion = "";
        public String installedType = "";
        public String installedStatus = "";
        public String installedVisibility = "";
        public String installedRating = "";
        public String installedDownloads = "";
        public String installedViews = "";
        public String installedCreated = "";
        public String installedUpdated = "";
        public String installedReleased = "";
        public String installedLastPlayed = "";
        public String installedPlayTime = "";
    }

    public static class ModpackContentFields extends ModpackContent {
        // Compatibility for 1.12.2 port
        public String modpackName = "";
        public String mcVersion = "";
        public String loader = "";
        public String loaderVersion = "";
    }

    public static class ModpackContentItem {
        public String file = "";
        public String sha1 = "";
        public String murmur = "";
        public String size = "0";
        public String type = "file";
        public boolean editable = false;
        public Set<String> list = Collections.emptySet();
    }
}
