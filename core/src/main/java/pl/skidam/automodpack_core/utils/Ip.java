package pl.skidam.automodpack_core.utils;

import com.google.gson.JsonObject;
import pl.skidam.automodpack_core.GlobalVariables;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URL;

public class Ip {

    public static String getPublic() {
        try {
            URL url = new URL("https://ip.seeip.org/json");
            BufferedReader reader = new BufferedReader(new InputStreamReader(url.openStream()));
            String response = reader.readLine();
            reader.close();

            JsonObject jsonObject = GlobalVariables.GSON.fromJson(response, JsonObject.class);
            return jsonObject.get("ip").getAsString();
        } catch (Exception e) {
            try {
                URL url = new URL("https://api.ipify.org?format=json");
                BufferedReader reader = new BufferedReader(new InputStreamReader(url.openStream()));
                String response = reader.readLine();
                reader.close();

                JsonObject jsonObject = GlobalVariables.GSON.fromJson(response, JsonObject.class);
                return jsonObject.get("ip").getAsString();
            } catch (Exception ex) {
                GlobalVariables.LOGGER.error("Failed to get public IP", ex);
                return null;
            }
        }
    }

    public static String getLocal() {
        try {
            java.net.InetAddress localHost = java.net.InetAddress.getLocalHost();
            return localHost.getHostAddress();
        } catch (Exception e) {
            GlobalVariables.LOGGER.error("Failed to get local IP", e);
            return null;
        }
    }
}
