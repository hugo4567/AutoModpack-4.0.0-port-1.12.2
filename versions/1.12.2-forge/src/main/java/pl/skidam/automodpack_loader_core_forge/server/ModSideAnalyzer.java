package pl.skidam.automodpack_loader_core_forge.server;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Classe chaque mod du modpack serveur par côté, en comparant la liste de mods
 * active du serveur à la liste de mods reçue pendant le handshake FML
 * (état HELLO de FMLHandshakeServerState, lignes 66-78 : client.modList()).
 *
 * <ul>
 *   <li>{@link ModSide#BOTH} : le mod est présent côté serveur et côté client.</li>
 *   <li>{@link ModSide#SERVER_ONLY} : le mod n'est que côté serveur ; le client
 *       ne l'a pas et c'est un candidat à la synchronisation automatique.</li>
 *   <li>{@link ModSide#CLIENT_ONLY} : le mod n'est que côté client (mod optionnel
 *       distribué dans le zip par l'admin) ; le serveur ne le possède pas et ne
 *       peut ni le vérifier ni le renvoyer.</li>
 * </ul>
 *
 * La logique est pure (aucune dépendance FML) pour être testable unitairement ;
 * le code applicatif appelle ces méthodes avec les listes réelles du handshake.
 */
public final class ModSideAnalyzer {

    public enum ModSide {
        BOTH, SERVER_ONLY, CLIENT_ONLY
    }

    private ModSideAnalyzer() {
    }

    /**
     * Classe un mod unique par côté.
     *
     * @param modId      identifiant du mod
     * @param serverMods versions des mods actifs côté serveur (modId -> version)
     * @param clientMods versions des mods déclarés par le client pendant le handshake
     * @return BOTH, SERVER_ONLY ou CLIENT_ONLY
     */
    public static ModSide analyze(String modId, Map<String, String> serverMods, Map<String, String> clientMods) {
        boolean onServer = serverMods != null && serverMods.containsKey(modId);
        boolean onClient = clientMods != null && clientMods.containsKey(modId);
        if (onServer && onClient) {
            return ModSide.BOTH;
        }
        return onServer ? ModSide.SERVER_ONLY : ModSide.CLIENT_ONLY;
    }

    /**
     * Classe tous les mods des deux listes. Les mods présents côté serveur sont
     * classés en premier (ordre stable), puis les mods exclusivement côté client
     * (les mods optionnels de l'admin) sont ajoutés en CLIENT_ONLY.
     *
     * @param serverMods versions des mods actifs côté serveur
     * @param clientMods versions des mods déclarés par le client pendant le handshake
     * @return modId -> côté, en lecture seule
     */
    public static Map<String, ModSide> analyzeAll(Map<String, String> serverMods, Map<String, String> clientMods) {
        Map<String, ModSide> result = new LinkedHashMap<>();
        if (serverMods != null) {
            for (String modId : serverMods.keySet()) {
                result.put(modId, analyze(modId, serverMods, clientMods));
            }
        }
        if (clientMods != null) {
            for (String modId : clientMods.keySet()) {
                if (!result.containsKey(modId)) {
                    result.put(modId, ModSide.CLIENT_ONLY);
                }
            }
        }
        return Collections.unmodifiableMap(result);
    }

    /**
     * Mods côté serveur que le client n'a pas, ou pas à la même version : ce sont
     * eux qui doivent être synchronisés vers le client (via les JARs résolus par
     * ModContainer.getSource()). La vérification de compatibilité réelle (ranges de
     * versions, NetworkCheckHandler) reste faite par NetworkModHolder.checkCompatible
     * pendant le handshake ; cette méthode est un classement par présence/version.
     *
     * @param serverMods versions des mods actifs côté serveur
     * @param clientMods versions des mods déclarés par le client pendant le handshake
     * @return identifiants des mods manquants ou divergents côté client, en ordre stable
     */
    public static Set<String> missingOnClient(Map<String, String> serverMods, Map<String, String> clientMods) {
        Set<String> missing = new LinkedHashSet<>();
        if (serverMods == null) {
            return missing;
        }
        for (Map.Entry<String, String> mod : serverMods.entrySet()) {
            String clientVersion = clientMods == null ? null : clientMods.get(mod.getKey());
            if (clientVersion == null || !clientVersion.equals(mod.getValue())) {
                missing.add(mod.getKey());
            }
        }
        return missing;
    }

    /**
     * Mods exclusivement côté client (optionnels de l'admin) : le serveur ne peut
     * pas les renvoyer, ils sont déjà sur le client. Utile pour le journalisation
     * et pour éviter de try de les synchroniser.
     *
     * @param serverMods versions des mods actifs côté serveur
     * @param clientMods versions des mods déclarés par le client pendant le handshake
     * @return identifiants des mods uniquement côté client, en ordre stable
     */
    public static Set<String> clientOnlyMods(Map<String, String> serverMods, Map<String, String> clientMods) {
        Set<String> clientOnly = new LinkedHashSet<>();
        if (clientMods == null) {
            return clientOnly;
        }
        for (String modId : clientMods.keySet()) {
            if (serverMods == null || !serverMods.containsKey(modId)) {
                clientOnly.add(modId);
            }
        }
        return clientOnly;
    }
}