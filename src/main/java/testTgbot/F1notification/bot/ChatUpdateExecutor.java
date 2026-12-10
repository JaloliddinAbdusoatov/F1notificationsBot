package testTgbot.F1notification.bot;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;

/** Runs each chat's updates in arrival order and limits outstanding work. */
final class ChatUpdateExecutor implements AutoCloseable {

    private final ExecutorService workers = Executors.newFixedThreadPool(8);
    private final Semaphore capacity = new Semaphore(512);
    private final Map<Long, CompletableFuture<Void>> tails = new ConcurrentHashMap<>();

    void submit(long chatId, Runnable action) {
        capacity.acquireUninterruptibly();
        CompletableFuture<Void> next = tails.compute(chatId, (id, previous) ->
                (previous == null ? CompletableFuture.completedFuture(null) : previous)
                        .handleAsync((unused, failure) -> {
                            action.run();
                            return null;
                        }, workers));
        next.whenComplete((unused, failure) -> {
            tails.remove(chatId, next);
            capacity.release();
        });
    }

    @Override
    public void close() {
        workers.shutdown();
    }
}
