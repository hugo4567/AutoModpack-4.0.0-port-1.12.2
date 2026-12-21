package pl.skidam.automodpack_loader_core_forge.platforms;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Version adaptée pour Java 8 de CurseForgeAPI
 */
public class CurseForgeAPI {
    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");
    public static final String BASE_URL = "https://api.curseforge.com/v1";

    public final String downloadUrl;
    public final String fileVersion;
    public final String fileName;
    public final String fileSize;
    public final String releaseType;
    public final String murmurHash;
    public final String sha1Hash;

    public CurseForgeAPI(String downloadUrl, String fileVersion, String fileName, String fileSize, String releaseType, String murmurHash, String sha1Hash) {
        this.downloadUrl = downloadUrl;
        this.fileVersion = fileVersion;
        this.fileName = fileName;
        this.fileSize = fileSize;
        this.releaseType = releaseType;
        this.murmurHash = murmurHash;
        this.sha1Hash = sha1Hash;
    }

    public static List<CurseForgeAPI> getModInfosFromFingerPrints(Map<String, String> hashes) {
        if (hashes == null || hashes.isEmpty()) return null;

        String requestUrl = BASE_URL + "/fingerprints";
        List<CurseForgeAPI> curseForgeAPIList = new ArrayList<>();

        try {
            JsonObject body = new JsonObject();
            JsonArray fingerprints = new JsonArray();
            for (String murmur : hashes.values()) {
                fingerprints.add(Long.parseLong(murmur));
            }
            body.add("fingerprints", fingerprints);

            JsonObject response = fetchPostJson(requestUrl, body);
            if (response == null || !response.has("data")) return null;

            JsonArray exactMatches = response.get("data").getAsJsonObject().get("exactMatches").getAsJsonArray();
            for (JsonElement match : exactMatches) {
                CurseForgeAPI api = parseJsonObject(match.getAsJsonObject(), hashes);
                if (api != null) curseForgeAPIList.add(api);
            }
        } catch (Exception e) {
            LOGGER.error("Failed to fetch data from CurseForge API", e);
        }

        return curseForgeAPIList;
    }

    private static CurseForgeAPI parseJsonObject(JsonObject match, Map<String, String> hashes) {
        JsonObject fileJson = match.get("file").getAsJsonObject();
        
        int releaseTypeInt = fileJson.get("releaseType").getAsInt();
        String releaseType = "release";
        if (releaseTypeInt == 2) releaseType = "beta";
        else if (releaseTypeInt == 3) releaseType = "alpha";

        JsonArray fileHashes = fileJson.getAsJsonArray("hashes");
        String sha1 = null;
        for (JsonElement h : fileHashes) {
            JsonObject ho = h.getAsJsonObject();
            if (ho.get("algo").getAsInt() == 1) { // SHA1
                String hash = ho.get("value").getAsString();
                if (hashes.containsKey(hash)) {
                    sha1 = hash;
                    break;
                }
            }
        }

        if (sha1 == null) return null;

        if (fileJson.get("downloadUrl").isJsonNull()) return null;
        String downloadUrl = fileJson.get("downloadUrl").getAsString();
        String fileName = fileJson.get("fileName").getAsString();
        String fileVersion = fileJson.get("displayName").getAsString();
        String fileSize = String.valueOf(fileJson.get("fileLength").getAsLong());
        String murmur = hashes.get(sha1);

        return new CurseForgeAPI(downloadUrl, fileVersion, fileName, fileSize, releaseType, murmur, sha1);
    }

    private static JsonObject fetchPostJson(String urlString, JsonObject body) throws Exception {
        URL url = new URL(urlString);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setRequestProperty("Accept", "application/json");
        // Note: CurseForge requires an API key in production, normally provided via headers
        // conn.setRequestProperty("x-api-key", "YOUR_KEY");
        conn.setDoOutput(true);

        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.toString().getBytes("UTF-8"));
        }

        if (conn.getResponseCode() != 200) return null;

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"))) {
            return new JsonParser().parse(reader).getAsJsonObject();
        } finally {
            conn.disconnect();
        }
    }
}
