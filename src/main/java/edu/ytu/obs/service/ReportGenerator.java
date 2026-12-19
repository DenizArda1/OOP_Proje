package edu.ytu.obs.service;

import edu.ytu.obs.model.Classroom;
import edu.ytu.obs.model.DayOfWeek;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.TimeSlot;
import edu.ytu.obs.persistence.DataStore;
import edu.ytu.obs.persistence.FilePersistenceManager;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML service stub generated
// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — async report on one background thread: snapshot under the write lock, lock-free computation, queue with at most one waiting report
public class ReportGenerator {
    public static final long DEFAULT_DELAY_MILLIS = 3000;
    private static final String UNASSIGNED = "(unassigned)";

    private final DataStore dataStore;
    private final TimetableConflictChecker conflictChecker = new TimetableConflictChecker();
    private final long delayMillis;
    private final Runnable afterSnapshot;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "report-generator");
        thread.setDaemon(true);
        return thread;
    });

    // Guards running and waiting only; never held while taking another lock.
    private final ReentrantLock queueLock = new ReentrantLock();
    private CompletableFuture<Report> running;
    private CompletableFuture<Report> waiting;

    public ReportGenerator(DataStore dataStore) {
        this(dataStore, DEFAULT_DELAY_MILLIS);
    }

    // delayMillis: simulated computation time, so "Preparing report..." is visible.
    public ReportGenerator(DataStore dataStore, long delayMillis) {
        this(dataStore, delayMillis, () -> { });
    }

    // Test hook: afterSnapshot runs on the report thread right after the snapshot is taken.
    ReportGenerator(DataStore dataStore, long delayMillis, Runnable afterSnapshot) {
        if (dataStore == null) {
            throw new IllegalArgumentException("dataStore must not be null");
        }
        if (delayMillis < 0) {
            throw new IllegalArgumentException("delayMillis must not be negative: " + delayMillis);
        }
        if (afterSnapshot == null) {
            throw new IllegalArgumentException("afterSnapshot must not be null");
        }
        this.dataStore = dataStore;
        this.delayMillis = delayMillis;
        this.afterSnapshot = afterSnapshot;
    }

    // Returns at once. If a report is running, the request waits in the queue; if one is already waiting,
    // no new report is made and the waiting report's future is returned.
    public CompletableFuture<Report> generateReportAsync() {
        queueLock.lock();
        try {
            if (running == null) {
                running = new CompletableFuture<>();
                CompletableFuture<Report> started = running;
                worker.execute(() -> produce(started));
                return started;
            }
            if (waiting == null) {
                waiting = new CompletableFuture<>();
            }
            return waiting;
        } finally {
            queueLock.unlock();
        }
    }

    private void produce(CompletableFuture<Report> result) {
        Report report = null;
        Throwable failure = null;
        try {
            Snapshot snapshot = takeSnapshot();
            afterSnapshot.run();
            if (delayMillis > 0) {
                Thread.sleep(delayMillis);
            }
            report = compute(snapshot);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            failure = e;
        } catch (Throwable e) {
            // Any failure still frees the queue below, so later reports are not blocked.
            failure = e;
        }
        startWaitingReport();
        if (failure == null) {
            result.complete(report);
        } else {
            result.completeExceptionally(failure);
        }
    }

    // The waiting report, if any, becomes the running one; it takes its own snapshot when it starts.
    private void startWaitingReport() {
        queueLock.lock();
        try {
            running = waiting;
            waiting = null;
            if (running != null) {
                CompletableFuture<Report> next = running;
                worker.execute(() -> produce(next));
            }
        } finally {
            queueLock.unlock();
        }
    }

    private record Snapshot(List<Section> sections, List<Classroom> classrooms) {
    }

    // Copies every section under the write lock, so the report sees one moment and no change runs meanwhile.
    // Lock order: persistence lock -> one section lock (inside getOccupancy).
    private Snapshot takeSnapshot() {
        Lock writeLock = FilePersistenceManager.getInstance().getRwLock().writeLock();
        writeLock.lock();
        try {
            Map<Classroom, Classroom> roomCopies = new LinkedHashMap<>();
            for (Classroom room : dataStore.getClassrooms()) {
                roomCopies.put(room, copyOf(room));
            }
            Map<Semester, Semester> semesterCopies = new LinkedHashMap<>();
            List<Section> copies = new ArrayList<>();
            for (Section section : dataStore.getSections()) {
                Section.Occupancy occupancy = section.getOccupancy();
                Semester semester = semesterCopies.computeIfAbsent(section.getSemester(), ReportGenerator::copyOf);
                Section copy = new Section(section.getSectionId(), section.getCourse(), semester,
                        section.getInstructorName(), occupancy.quota());
                copy.setEnrolledCount(occupancy.enrolledCount());
                List<TimeSlot> slots = new ArrayList<>();
                for (TimeSlot slot : section.getTimeSlots()) {
                    slots.add(new TimeSlot(slot.getDay(), slot.getStartHour(), slot.getEndHour()));
                }
                copy.setTimeSlots(slots);
                Classroom room = section.getClassroom();
                if (room != null) {
                    copy.setClassroom(roomCopies.computeIfAbsent(room, ReportGenerator::copyOf));
                }
                copies.add(copy);
            }
            return new Snapshot(copies, new ArrayList<>(roomCopies.values()));
        } finally {
            writeLock.unlock();
        }
    }

    private static Semester copyOf(Semester semester) {
        return new Semester(semester.getName(), semester.getRegistrationStart(), semester.getRegistrationEnd());
    }

    private static Classroom copyOf(Classroom room) {
        return new Classroom(room.getRoomId(), room.getCapacity(), room.getBuilding());
    }

    // Runs without any lock: it only reads the snapshot copies.
    private Report compute(Snapshot snapshot) {
        Map<String, List<Section>> bySemester = new TreeMap<>();
        for (Section section : snapshot.sections()) {
            bySemester.computeIfAbsent(semesterName(section.getSemester()), k -> new ArrayList<>()).add(section);
        }
        List<SemesterReport> parts = new ArrayList<>();
        for (Map.Entry<String, List<Section>> entry : bySemester.entrySet()) {
            parts.add(semesterReport(entry.getKey(), entry.getValue(), snapshot.classrooms()));
        }
        return new Report(parts);
    }

    private SemesterReport semesterReport(String semesterName, List<Section> sections, List<Classroom> classrooms) {
        List<Section> sorted = new ArrayList<>(sections);
        sorted.sort(Comparator.comparing(Section::getSectionId));
        return new SemesterReport(semesterName, sectionOccupancy(sorted), classroomOccupancy(sorted, classrooms),
                instructorLoad(sorted), classroomConflicts(sorted));
    }

    private static List<SectionOccupancy> sectionOccupancy(List<Section> sections) {
        List<SectionOccupancy> rows = new ArrayList<>();
        for (Section s : sections) {
            rows.add(new SectionOccupancy(s.getSectionId(), s.getCourse().getCourseCode(),
                    s.getEnrolledCount(), s.getQuota()));
        }
        return rows;
    }

    // Classrooms with no section in this semester still appear, with 0 minutes.
    private static List<ClassroomOccupancy> classroomOccupancy(List<Section> sections, List<Classroom> classrooms) {
        Map<Classroom, Integer> usedMinutes = new LinkedHashMap<>();
        for (Classroom room : classrooms) {
            usedMinutes.put(room, 0);
        }
        for (Section s : sections) {
            if (s.getClassroom() != null) {
                usedMinutes.merge(s.getClassroom(), minutesOf(s), Integer::sum);
            }
        }
        int available = availableMinutesPerWeek();
        List<ClassroomOccupancy> rows = new ArrayList<>();
        for (Map.Entry<Classroom, Integer> entry : usedMinutes.entrySet()) {
            Classroom room = entry.getKey();
            rows.add(new ClassroomOccupancy(room.getRoomId(), room.getBuilding(), entry.getValue(), available));
        }
        return rows;
    }

    private static List<InstructorLoad> instructorLoad(List<Section> sections) {
        Map<String, int[]> totals = new TreeMap<>();
        for (Section s : sections) {
            String name = s.getInstructorName();
            if (name == null || name.isBlank()) {
                name = UNASSIGNED;
            }
            int[] t = totals.computeIfAbsent(name, k -> new int[3]);
            t[0]++;
            t[1] += s.getEnrolledCount();
            t[2] += minutesOf(s);
        }
        List<InstructorLoad> rows = new ArrayList<>();
        for (Map.Entry<String, int[]> entry : totals.entrySet()) {
            int[] t = entry.getValue();
            rows.add(new InstructorLoad(entry.getKey(), t[0], t[1], t[2]));
        }
        return rows;
    }

    // Each pair is listed once. SectionManager rejects these, so they appear only if data was changed around it.
    private List<ClassroomConflict> classroomConflicts(List<Section> sections) {
        List<Section> withRoom = new ArrayList<>();
        for (Section s : sections) {
            if (s.getClassroom() != null) {
                withRoom.add(s);
            }
        }
        List<ClassroomConflict> rows = new ArrayList<>();
        for (Section s : withRoom) {
            for (Section other : conflictChecker.findClassroomConflicts(s, withRoom)) {
                if (s.getSectionId().compareTo(other.getSectionId()) < 0) {
                    Classroom room = s.getClassroom();
                    rows.add(new ClassroomConflict(room.getRoomId(), room.getBuilding(),
                            s.getSectionId(), other.getSectionId()));
                }
            }
        }
        return rows;
    }

    private static int minutesOf(Section section) {
        int minutes = 0;
        for (TimeSlot slot : section.getTimeSlots()) {
            minutes += (int) Duration.between(slot.getStartHour(), slot.getEndHour()).toMinutes();
        }
        return minutes;
    }

    // 5 days x 08:00-18:00 = 50 hours.
    private static int availableMinutesPerWeek() {
        int perDay = (int) Duration.between(TimeSlot.EARLIEST_START, TimeSlot.LATEST_END).toMinutes();
        return DayOfWeek.values().length * perDay;
    }

    private static String semesterName(Semester semester) {
        return semester.getName() == null ? "(unnamed semester)" : semester.getName();
    }
}
