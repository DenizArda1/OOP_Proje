package edu.ytu.obs.persistence;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.CodeSource;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Consumer;
import java.util.stream.Stream;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML persistence stub generated
// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — singleton with one fair read/write lock; CSV saveAll/loadAll through a temporary folder, recovery, initial data and auto-save
// AI: Claude Code (Sonnet 5.6) — reviewed by Berrak Başak, 22.12.2026 — Corrected after review: no saving after rejected rows; non-UTF-8 files named in the error; data folder next to the jar (project folder for a jar in target); default admin when no staff was loaded
// AI: Claude Code (Opus 5.6) — reviewed by Berrak Başak, 22.12.2026 — Added a lock file against a second copy; fixed saving and loading problems
public class FilePersistenceManager {
    // Created eagerly when the class is loaded, which the JVM does exactly once and thread-safely.
    private static final FilePersistenceManager INSTANCE = new FilePersistenceManager();

    // Next to the jar when run from one (the project folder for a jar in target), otherwise in the working directory.
    public static final Path DEFAULT_DIR = dataDirFor(codeLocation());
    public static final Duration AUTO_SAVE_INTERVAL = Duration.ofMinutes(5);
    static final String COMPLETE = "COMPLETE";
    static final String REJECTED = "rejected.csv";
    // Written first in every file so Excel reads the files as UTF-8.
    private static final String BOM = "\uFEFF";

    // Read lock: enrollment, drop and section changes (they may run in parallel).
    // Write lock: loadAll, the snapshot of saveAll, report snapshots, section updates, course and capacity changes (nothing else runs meanwhile).
    // Never request the write lock while holding the read lock: the read lock cannot be upgraded and the thread would wait forever.
    // Fair mode: the lock is granted in arrival order, so a waiting writer is not overtaken by a stream of new readers.
    private final ReadWriteLock rwLock = new ReentrantReadWriteLock(true);

    // One save or load at a time. Order: saveLock -> rwLock -> one section lock.
    private final ReentrantLock saveLock = new ReentrantLock();

    // Guarded by this object's monitor; only start/stop use it and they take no other lock.
    private ScheduledExecutorService autoSave;

    // Folders whose last load left rows out; saving there would erase those rows. Guarded by saveLock.
    private final Set<Path> blockedDirs = new HashSet<>();

    // Held while the application runs; the operating system frees it even after a crash. Guarded by this object's monitor.
    private FileLock appLock;

    private FilePersistenceManager() {
    }

    public static FilePersistenceManager getInstance() {
        return INSTANCE;
    }

    public ReadWriteLock getRwLock() {
        return rwLock;
    }

    public void saveAll(DataStore store) {
        saveAll(store, DEFAULT_DIR);
    }

    // Throws UncheckedIOException if the files cannot be written (for example one is open in Excel);
    // the previous data folder is then left as it was.
    public void saveAll(DataStore store, Path dir) {
        save(store, dir, () -> { });
    }

    // Test hook: afterSnapshot runs right after the snapshot, while this save still holds saveLock.
    void save(DataStore store, Path dir, Runnable afterSnapshot) {
        saveLock.lock();
        try {
            if (blockedDirs.contains(key(dir))) {
                throw new IllegalStateException(
                        "Saving is off: some rows could not be read and would be erased. Fix the files and restart.");
            }
            Map<String, String> files;
            Lock writeLock = rwLock.writeLock();
            writeLock.lock();
            try {
                files = DataFiles.render(store);
            } finally {
                writeLock.unlock();
            }
            afterSnapshot.run();
            // Files are written without the write lock: they only use the text taken above.
            writeFolder(dir, files);
        } catch (IOException e) {
            throw new UncheckedIOException(Files.isDirectory(dir)
                    ? "Save failed; the previous data is kept"
                    : "Save failed; cannot write to " + key(dir), e);
        } finally {
            saveLock.unlock();
        }
    }

    public LoadResult loadAll(DataStore store) {
        return loadAll(store, DEFAULT_DIR);
    }

    // Fills an empty store. With no data folder, or a folder never saved to, creates the initial data and saves it at once.
    public LoadResult loadAll(DataStore store, Path dir) {
        if (!store.getCourses().isEmpty() || !store.getSections().isEmpty() || !store.getClassrooms().isEmpty()
                || !store.getSemesters().isEmpty() || !store.getStudents().isEmpty()
                || !store.getStaffMembers().isEmpty() || !store.getEnrollments().isEmpty()) {
            throw new IllegalArgumentException("loadAll needs an empty DataStore");
        }
        saveLock.lock();
        try {
            boolean created;
            boolean defaultAdminAdded = false;
            int rejectedRows = 0;
            Lock writeLock = rwLock.writeLock();
            writeLock.lock();
            try {
                recover(dir);
                created = !Files.isDirectory(dir) || neverSavedTo(dir);
                if (created) {
                    InitialData.fill(store, LocalDate.now());
                } else {
                    List<DataFiles.Rejected> rejected = DataFiles.load(store, readFiles(dir));
                    writeRejected(dir, rejected);
                    rejectedRows = rejected.size();
                    if (store.getStaffMembers().isEmpty()) {
                        // Without any staff account nobody could manage the data.
                        InitialData.addAdmin(store);
                        defaultAdminAdded = true;
                    }
                }
                if (rejectedRows > 0) {
                    blockedDirs.add(key(dir));
                } else {
                    blockedDirs.remove(key(dir));
                }
            } finally {
                writeLock.unlock();
            }
            if (created) {
                // saveLock is reentrant; the write lock is no longer held, so the lock order is kept.
                save(store, dir, () -> { });
            }
            return new LoadResult(rejectedRows, created, defaultAdminAdded);
        } catch (IOException e) {
            throw new UncheckedIOException("Load failed", e);
        } finally {
            saveLock.unlock();
        }
    }

    public boolean lockDataFolder() {
        return lockDataFolder(DEFAULT_DIR);
    }

    // False if another running copy uses the folder: each copy would overwrite what the other one saved.
    // The lock file is next to the folder, because the folder itself is replaced at every save.
    synchronized boolean lockDataFolder(Path dir) {
        FileChannel channel = null;
        try {
            Path file = sibling(key(dir), ".lock");
            Files.createDirectories(file.getParent());
            channel = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            FileLock lock = channel.tryLock();
            if (lock != null) {
                appLock = lock;
                return true;
            }
        } catch (OverlappingFileLockException e) {
            // Already locked by this program; handled like a lock held by another one.
        } catch (IOException e) {
            closeQuietly(channel);
            throw new UncheckedIOException("cannot write next to " + key(dir), e);
        }
        closeQuietly(channel);
        return false;
    }

    synchronized void unlockDataFolder() {
        if (appLock != null) {
            closeQuietly(appLock.acquiredBy());
            appLock = null;
        }
    }

    private static void closeQuietly(AutoCloseable resource) {
        try {
            if (resource != null) {
                resource.close();
            }
        } catch (Exception e) {
            // Nothing was written through it, so nothing is lost.
        }
    }

    // Saves every AUTO_SAVE_INTERVAL on a daemon thread; a failed save is passed to onFailure and retried next time.
    public synchronized void startAutoSave(DataStore store, Consumer<RuntimeException> onFailure) {
        if (autoSave != null) {
            throw new IllegalStateException("auto-save is already running");
        }
        autoSave = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "auto-save");
            thread.setDaemon(true);
            return thread;
        });
        long minutes = AUTO_SAVE_INTERVAL.toMinutes();
        autoSave.scheduleWithFixedDelay(() -> {
            try {
                saveAll(store);
            } catch (RuntimeException e) {
                onFailure.accept(e);
            }
        }, minutes, minutes, TimeUnit.MINUTES);
    }

    // A save already running is allowed to finish (not interrupted); no new one starts.
    public synchronized void stopAutoSave() {
        if (autoSave != null) {
            autoSave.shutdown();
            autoSave = null;
        }
    }

    // ---------- folders ----------

    // The new files go to <dir>.tmp, marked COMPLETE last; then <dir> -> <dir>.old, <dir>.tmp -> <dir>, <dir>.old deleted.
    // Windows cannot move a folder onto a non-empty one, hence the three steps.
    private static void writeFolder(Path dir, Map<String, String> files) throws IOException {
        Path tmp = sibling(dir, ".tmp");
        Path old = sibling(dir, ".old");
        recover(dir);
        deleteTree(tmp);
        Files.createDirectories(tmp);
        for (Map.Entry<String, String> file : files.entrySet()) {
            Files.writeString(tmp.resolve(file.getKey()), BOM + file.getValue(), StandardCharsets.UTF_8);
        }
        // Everything else in the folder (rejected.csv, a user's backup) is carried over so it is not lost.
        copyOtherFiles(dir, tmp, files.keySet());
        Files.createFile(tmp.resolve(COMPLETE));

        if (Files.exists(dir)) {
            Files.move(dir, old);
        }
        try {
            Files.move(tmp, dir);
        } catch (IOException e) {
            if (Files.exists(old) && !Files.exists(dir)) {
                Files.move(old, dir);
            }
            throw e;
        }
        // The new data is in place, so a leftover old folder must not turn the save into a failure.
        tryDeleteTree(old);
    }

    private static void copyOtherFiles(Path dir, Path tmp, Set<String> dataFiles) throws IOException {
        if (!Files.exists(dir)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(dir)) {
            for (Path p : paths.toList()) {
                Path relative = dir.relativize(p);
                String top = relative.getName(0).toString();
                if (!p.equals(dir) && !dataFiles.contains(top) && !top.equals(COMPLETE)) {
                    Files.copy(p, tmp.resolve(relative));
                }
            }
        }
    }

    // A folder without the COMPLETE mark and without any data file, for example one made by hand.
    private static boolean neverSavedTo(Path dir) {
        return !Files.exists(dir.resolve(COMPLETE))
                && DataFiles.HEADERS.keySet().stream().noneMatch(name -> Files.exists(dir.resolve(name)));
    }

    // Finishes or undoes a swap that a crash interrupted.
    private static void recover(Path dir) throws IOException {
        Path tmp = sibling(dir, ".tmp");
        Path old = sibling(dir, ".old");
        if (!Files.exists(dir)) {
            if (Files.exists(tmp.resolve(COMPLETE))) {
                Files.move(tmp, dir);
            } else if (Files.exists(old)) {
                Files.move(old, dir);
            }
        }
        if (Files.exists(dir)) {
            tryDeleteTree(tmp);
            tryDeleteTree(old);
        }
    }

    private static Map<String, String> readFiles(Path dir) throws IOException {
        Map<String, String> files = new LinkedHashMap<>();
        for (String name : DataFiles.HEADERS.keySet()) {
            Path file = dir.resolve(name);
            if (Files.exists(file)) {
                String text;
                try {
                    text = Files.readString(file, StandardCharsets.UTF_8);
                } catch (CharacterCodingException e) {
                    throw new UncheckedIOException(
                            file + " is not UTF-8. Save it again with the UTF-8 encoding and restart.", e);
                }
                files.put(name, text.startsWith(BOM) ? text.substring(1) : text);
            }
        }
        return files;
    }

    // Replaces the list of the previous load: the files are unchanged since then, so the same rows would repeat.
    private static void writeRejected(Path dir, List<DataFiles.Rejected> rejected) throws IOException {
        if (rejected.isEmpty()) {
            return;
        }
        StringBuilder text = new StringBuilder(BOM);
        text.append(Csv.line(List.of("time", "file", "line", "reason", "row")));
        String time = LocalDateTime.now().withNano(0).toString();
        for (DataFiles.Rejected r : rejected) {
            text.append(Csv.line(List.of(time, r.file(), String.valueOf(r.lineNumber()),
                    r.reason() == null ? "" : r.reason(), r.raw())));
        }
        Files.writeString(dir.resolve(REJECTED), text.toString(), StandardCharsets.UTF_8);
    }

    private static Path key(Path dir) {
        return dir.toAbsolutePath().normalize();
    }

    static Path dataDirFor(Path codeLocation) {
        if (codeLocation != null && codeLocation.getFileName() != null
                && codeLocation.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar")) {
            Path folder = codeLocation.getParent();
            // mvn clean deletes target, so a jar run from there uses the project's data folder.
            if (folder != null && folder.endsWith("target") && folder.getParent() != null
                    && Files.exists(folder.resolveSibling("pom.xml"))) {
                return folder.resolveSibling("data");
            }
            return codeLocation.resolveSibling("data");
        }
        return Path.of("data");
    }

    // Where this class was loaded from: the jar, or a classes folder. Null if it cannot be told.
    private static Path codeLocation() {
        try {
            CodeSource source = FilePersistenceManager.class.getProtectionDomain().getCodeSource();
            return source == null ? null : Path.of(source.getLocation().toURI());
        } catch (URISyntaxException | RuntimeException e) {
            return null;
        }
    }

    private static Path sibling(Path dir, String suffix) {
        return dir.resolveSibling(dir.getFileName() + suffix);
    }

    private static void deleteTree(Path path) throws IOException {
        if (!Files.exists(path)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(path)) {
            for (Path p : paths.sorted(Comparator.reverseOrder()).toList()) {
                // Windows refuses to delete a read-only file.
                p.toFile().setWritable(true);
                Files.delete(p);
            }
        }
    }

    // For leftovers: if one stays, the next save or load tries again.
    private static void tryDeleteTree(Path path) {
        try {
            deleteTree(path);
        } catch (IOException e) {
            // Not needed any more, so the data is not affected.
        }
    }

    // Test helper: true while another thread waits for saveLock.
    boolean hasQueuedSave() {
        return saveLock.hasQueuedThreads();
    }
}
