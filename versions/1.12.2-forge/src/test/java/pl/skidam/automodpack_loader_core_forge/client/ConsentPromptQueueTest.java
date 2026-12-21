package pl.skidam.automodpack_loader_core_forge.client;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsentPromptQueueTest {

    @Test
    void waitsForConnectionScreenToCloseAndShowsEachPromptOnce() {
        ConsentPromptQueue queue = new ConsentPromptQueue();
        AtomicInteger calls = new AtomicInteger();
        queue.add(calls::incrementAndGet);

        assertFalse(queue.showNext(true));
        assertEquals(0, calls.get());
        assertTrue(queue.showNext(false));
        assertEquals(1, calls.get());
        assertFalse(queue.showNext(false));
    }
}