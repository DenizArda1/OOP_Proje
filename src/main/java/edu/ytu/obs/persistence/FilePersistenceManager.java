package edu.ytu.obs.persistence;

import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML persistence stub generated
// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 19.12.2026 — Made FilePersistenceManager a singleton as decided by Berrak Başak, so every class shares one read/write lock; the lock is created in fair mode; the instance keeps no state besides the lock
public class FilePersistenceManager {
    // Created eagerly when the class is loaded, which the JVM does exactly once and thread-safely.
    private static final FilePersistenceManager INSTANCE = new FilePersistenceManager();

    // Read lock: enrollment, drop and section changes (they may run in parallel).
    // Write lock: saveAll/loadAll, report snapshots and classroom capacity changes (nothing else runs meanwhile).
    // Never request the write lock while holding the read lock: the read lock cannot be upgraded and the thread would wait forever.
    // Fair mode: the lock is granted in arrival order, so a waiting writer is not overtaken by a stream of new readers.
    private final ReadWriteLock rwLock = new ReentrantReadWriteLock(true);

    private FilePersistenceManager() {
    }

    public static FilePersistenceManager getInstance() {
        return INSTANCE;
    }

    public ReadWriteLock getRwLock() {
        return rwLock;
    }

    public void saveAll(DataStore store) {
        throw new UnsupportedOperationException("TODO (Kisi 2): Save DataStore to files safely");
    }

    public void loadAll(DataStore store) {
        throw new UnsupportedOperationException("TODO (Kisi 2): Load DataStore from files safely");
    }
}
