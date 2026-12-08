package com.orbit.util;

import javafx.concurrent.Task;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Runs database work off the JavaFX Application Thread using {@link Task}
 * and delivers results or errors back on the UI thread.
 */
public final class AsyncRunner {

    private static final Logger log = LoggerFactory.getLogger(AsyncRunner.class);
    private static final ExecutorService POOL = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "orbit-db-worker");
        t.setDaemon(true);
        return t;
    });

    private AsyncRunner() {}

    public static <T> void run(Callable<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return work.call();
            }
        };
        task.setOnSucceeded(e -> onSuccess.accept(task.getValue()));
        task.setOnFailed(e -> {
            Throwable ex = task.getException();
            log.warn("Background task failed: {}", ex != null ? ex.getMessage() : "unknown", ex);
            if (onError != null) onError.accept(ex);
        });
        POOL.submit(task);
    }

    public static void shutdown() {
        POOL.shutdownNow();
    }
}
