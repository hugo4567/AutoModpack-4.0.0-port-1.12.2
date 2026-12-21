package pl.skidam.automodpack_loader_core_forge.platforms;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * Version adaptée pour Java 8 de ModrinthAPI
 */
public class ModrinthAPI {
    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");
    private static final String BASE_URL = "https://api.modrinth.com/v2";

    public final String modrinthID;
    public final String requestUrl;
    public final String downloadUrl;
    public final String fileVersion;
    public final String fileName;
    public final long fileSize;
    public final String releaseType;
    public final String SHA1Hash;

    public ModrinthAPI(String modrinthID, String requestUrl, String downloadUrl, String fileVersion, String fileName, long fileSize, String releaseType, String SHA1Hash) {
        this.modrinthID = modrinthID;
        this.requestUrl = requestUrl;
        this.downloadUrl = downloadUrl;
        this.fileVersion = fileVersion;
        this.fileName = fileName;
        this.fileSize = fileSize;
        this.releaseType = releaseType;
        this.SHA1Hash = SHA1Hash;
    }

    public static List<ModrinthAPI> getModInfosFromID(String modrinthID, String mcVersion) {
        String modLoader = "forge";
        String requestUrl = BASE_URL + "/project/" + modrinthID + "/version?loaders=[\"" + modLoader + "\"]&game_versions=[\"" + mcVersion + "\"]";
        requestUrl = requestUrl.replace("\"", "%22");

        List<ModrinthAPI> modrinthAPIList = new ArrayList<>();

        try {
            JsonElement jsonElement = fetchJson(requestUrl);
            if (jsonElement == null || !jsonElement.isJsonArray()) {
                LOGGER.warn("Can't find mod for your client, tried link " + requestUrl);
                return null;
            }

            JsonArray JSONArray = jsonElement.getAsJsonArray();
            for (JsonElement element : JSONArray) {
                JsonObject JSONObject = element.getAsJsonObject();
                modrinthAPIList.add(parseSingleObject(modrinthID, requestUrl, JSONObject));
            }
        } catch (Exception e) {
            LOGGER.error("Error fetching Modrinth data", e);
        }

        return modrinthAPIList;
    }

    public static ModrinthAPI getModInfoFromSHA1(String sha1) {
        if (sha1 == null || sha1.isEmpty()) return null;

        String requestUrl = BASE_URL + "/version_file/" + sha1 + "?algorithm=sha1";
        try {
            JsonElement jsonElement = fetchJson(requestUrl);
            if (jsonElement == null || !jsonElement.isJsonObject()) return null;
            
            JsonObject jsonObject = jsonElement.getAsJsonObject();
            return parseSingleObject(jsonObject.get("project_id").getAsString(), requestUrl, jsonObject);
        } catch (Exception e) {
            LOGGER.error("Error fetching Modrinth data by SHA1", e);
        }
        return null;
    }

    private static ModrinthAPI parseSingleObject(String modrinthID, String requestUrl, JsonObject JSONObject) {
        String fileVersion = JSONObject.get("version_number").getAsString();
        String releaseType = JSONObject.get("version_type").getAsString();

        JsonObject JSONObjectFiles = JSONObject.getAsJsonArray("files").get(0).getAsJsonObject();

        String downloadUrl = JSONObjectFiles.get("url").getAsString();
        String fileName = JSONObjectFiles.get("filename").getAsString();
        long fileSize = JSONObjectFiles.get("size").getAsLong();
        String SHA1Hash = JSONObjectFiles.get("hashes").getAsJsonObject().get("sha1").getAsString();

        return new ModrinthAPI(modrinthID, requestUrl, downloadUrl, fileVersion, fileName, fileSize, releaseType, SHA1Hash);
    }

    private static JsonElement fetchJson(String urlString) throws Exception {
        URL url = new URL(urlString);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setRequestProperty("User-Agent", "AutoModpack/1.12.2");
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);

        if (conn.getResponseCode() != 200) return null;

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"))) {
            return new JsonParser().parse(reader);
        } finally {
            conn.disconnect();
        }
    }
}
