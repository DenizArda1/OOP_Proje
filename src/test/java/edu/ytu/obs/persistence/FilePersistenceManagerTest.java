package edu.ytu.obs.persistence;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReferenceArray;

import static org.junit.jupiter.api.Assertions.assertSame;

// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 19.12.2026 — Singleton tests selected by Berrak Başak: same instance on repeated calls, same lock on repeated calls, same instance from many threads
class FilePersistenceManagerTest {

    @Test
    void getInstance_calledTwice_returnsSameObject() {
        assertSame(FilePersistenceManager.getInstance(), FilePersistenceManager.getInstance());
    }

    @Test
    void getRwLock_calledTwice_returnsSameLock() {
        FilePersistenceManager manager = FilePersistenceManager.getInstance();
        assertSame(manager.getRwLock(), manager.getRwLock());
    }

    @Test
    void getInstance_fromManyThreadsAtOnce_allGetSameObject() throws InterruptedException {
        int threadCount = 50;
        AtomicReferenceArray<FilePersistenceManager> seen = new AtomicReferenceArray<>(threadCount);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < threadCount; i++) {
            int index = i;
            Thread thread = new Thread(() -> {
                try {
                    startGate.await();
                    seen.set(index, FilePersistenceManager.getInstance());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            threads.add(thread);
            thread.start();
        }
        startGate.countDown();
        for (Thread thread : threads) {
            thread.join(5_000);
        }

        FilePersistenceManager expected = FilePersistenceManager.getInstance();
        for (int i = 0; i < threadCount; i++) {
            assertSame(expected, seen.get(i), "thread " + i + " got a different instance");
        }
    }
}
