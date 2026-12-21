package pl.skidam.automodpack_loader_core_forge.server;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientSelectionStoreTest {

    @Test
    void twoClientsKeepIndependentSelections() {
        ClientSelectionStore store = new ClientSelectionStore();

        Set<String> clientA = new HashSet<>(Arrays.asList("alpha.jar", "beta.jar"));
        Set<String> clientB = new HashSet<>(Collections.singletonList("gamma.jar"));

        store.put("10.0.0.1", clientA);
        store.put("10.0.0.2", clientB);

        // Each client gets its own selection: concurrent connections no longer
        // overwrite each other's JAR list.
        assertEquals(clientA, store.get("10.0.0.1"));
        assertEquals(clientB, store.get("10.0.0.2"));
    }

    @Test
    void putReplacesPreviousSelection() {
        ClientSelectionStore store = new ClientSelectionStore();

        store.put("10.0.0.1", Collections.singleton("old.jar"));
        store.put("10.0.0.1", Collections.singleton("new.jar"));

        Set<String> selection = store.get("10.0.0.1");
        assertNotNull(selection);
        assertTrue(selection.contains("new.jar"));
        assertEquals(1, selection.size());
    }

    @Test
    void storedSetIsUnmodifiableCopy() {
        ClientSelectionStore store = new ClientSelectionStore();

        Set<String> original = new HashSet<>(Collections.singletonList("a.jar"));
        store.put("10.0.0.1", original);

        // Mutating the caller's set afterwards must not affect the stored selection.
        original.add("b.jar");
        Set<String> selection = store.get("10.0.0.1");
        assertNotNull(selection);
        assertEquals(1, selection.size());
        assertTrue(selection.contains("a.jar"));
    }

    @Test
    void expiredEntriesAreNotReturned() throws InterruptedException {
        ClientSelectionStore store = new ClientSelectionStore(1L);
        store.put("10.0.0.1", Collections.singleton("a.jar"));

        // Let the 1 ms lifetime elapse so the entry is definitely expired.
        Thread.sleep(5L);

        assertNull(store.get("10.0.0.1"));
    }

    @Test
    void unknownAndNullKeysReturnNull() {
        ClientSelectionStore store = new ClientSelectionStore();
        store.put("10.0.0.1", Collections.singleton("a.jar"));

        assertNull(store.get("10.0.0.2"));
        assertNull(store.get(null));
    }

    @Test
    void putIgnoresNullArguments() {
        ClientSelectionStore store = new ClientSelectionStore();

        store.put(null, Collections.singleton("a.jar"));
        store.put("10.0.0.1", null);

        assertNull(store.get(null));
        assertNull(store.get("10.0.0.1"));
    }

    @Test
    void clearRemovesEverySelection() {
        ClientSelectionStore store = new ClientSelectionStore();
        store.put("10.0.0.1", Collections.singleton("a.jar"));
        store.put("10.0.0.2", Collections.singleton("b.jar"));

        store.clear();

        assertNull(store.get("10.0.0.1"));
        assertNull(store.get("10.0.0.2"));
    }
}