package edu.ytu.obs.persistence;

import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML persistence stub generated
public class FilePersistenceManager {
    private final ReadWriteLock rwLock = new ReentrantReadWriteLock();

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
