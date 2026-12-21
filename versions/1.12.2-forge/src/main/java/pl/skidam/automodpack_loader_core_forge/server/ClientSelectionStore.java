package pl.skidam.automodpack_loader_core_forge.server;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-client JAR selections, keyed by client IP address, with a time-to-live.
 *
 * <p>During the FML handshake each connecting client gets its own selection of JARs
 * (via {@link ServerModpackHttpServer#prepareForClient}). Storing selections per
 * client address instead of a single shared field ensures that two clients connecting
 * at the same time with different modpack needs do not overwrite each other's
 * selection. Entries expire automatically so stale selections do not linger forever.
 */
final class ClientSelectionStore {

    /** Default lifetime of a per-client selection: 15 minutes. */
    static final long DEFAULT_TTL_MS = 15L * 60L * 1000L;

    private final long entryTtlMs;
    private final ConcurrentHashMap<String, Entry> selections = new ConcurrentHashMap<>();

    ClientSelectionStore() {
        this(DEFAULT_TTL_MS);
    }

    ClientSelectionStore(long entryTtlMs) {
        this.entryTtlMs = entryTtlMs;
    }

    /** Stores (or replaces) the JAR selection for a client key. */
    void put(String clientKey, Set<String> jars) {
        if (clientKey == null || jars == null) {
            return;
        }
        Set<String> copy = Collections.unmodifiableSet(new HashSet<>(jars));
        selections.put(clientKey, new Entry(copy, System.currentTimeMillis() + entryTtlMs));
    }

    /**
     * Returns the JAR selection for a client key, or {@code null} when unknown or expired.
     */
    Set<String> get(String clientKey) {
        if (clientKey == null) {
            return null;
        }
        Entry entry = selections.get(clientKey);
        if (entry == null) {
            return null;
        }
        if (System.currentTimeMillis() > entry.expiresAt) {
            selections.remove(clientKey, entry);
            return null;
        }
        return entry.jars;
    }

    /** Removes every stored selection. */
    void clear() {
        selections.clear();
    }

    private static final class Entry {
        final Set<String> jars;
        final long expiresAt;

        Entry(Set<String> jars, long expiresAt) {
            this.jars = jars;
            this.expiresAt = expiresAt;
        }
    }
}