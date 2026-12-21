package pl.skidam.automodpack_loader_core_forge.client;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

final class ConsentPromptQueue {

    private final Queue<Runnable> prompts = new ConcurrentLinkedQueue<>();

    void add(Runnable prompt) {
        prompts.add(prompt);
    }

    boolean showNext(boolean screenBusy) {
        if (screenBusy) {
            return false;
        }
        Runnable prompt = prompts.poll();
        if (prompt == null) {
            return false;
        }
        prompt.run();
        return true;
    }
}