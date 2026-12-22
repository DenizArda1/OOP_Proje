package edu.ytu.obs.persistence;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReferenceArray;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 19.12.2026 — Singleton tests selected by Berrak Başak: same instance on repeated calls, same lock on repeated calls, same instance from many threads
// AI: Claude Code (Sonnet 5.6) — reviewed by Berrak Başak, 22.12.2026 — data folder location test
class FilePersistenceManagerTest {

    @TempDir
    Path temp;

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

    // The data folder depended on the working directory, so starting the jar from
    // elsewhere showed an empty data set.
    @Test
    void dataDirFor_jar_isNextToTheJar_otherwiseRelative() {
        Path jar = temp.resolve("app").resolve("12.jar");
        assertEquals(temp.resolve("app").resolve("data"), FilePersistenceManager.dataDirFor(jar));
        assertEquals(Path.of("data"), FilePersistenceManager.dataDirFor(temp.resolve("classes")));
        assertEquals(Path.of("data"), FilePersistenceManager.dataDirFor(null));
    }

    // A jar run from the build folder must not keep its data there: mvn clean would delete it.
    @Test
    void dataDirFor_jarInProjectTargetFolder_usesTheProjectDataFolder() throws Exception {
        Path project = temp.resolve("project");
        Files.createDirectories(project.resolve("target"));
        Files.createFile(project.resolve("pom.xml"));

        assertEquals(project.resolve("data"),
                FilePersistenceManager.dataDirFor(project.resolve("target").resolve("obs.jar")));
    }
}
