package edu.ytu.obs.service;

import edu.ytu.obs.model.Classroom;
import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.DayOfWeek;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.TimeSlot;
import edu.ytu.obs.persistence.DataStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — ReportGenerator tests selected by Berrak Başak
// AI: Claude Code (Sonnet 5.5) — reviewed by Berrak Başak, 22.12.2026 — semesters are registered in the store before sections are created (createSection now requires it)
class ReportGeneratorTest {

    private static final int WEEK_MINUTES = 50 * 60;

    private DataStore store;
    private SectionManager manager;
    private Course oop;
    private Semester fall;
    private Semester spring;
    private Classroom d101;

    // Test hook state: the report thread signals the snapshot, then waits for release.
    private final CountDownLatch snapshotTaken = new CountDownLatch(1);
    private final CountDownLatch release = new CountDownLatch(1);
    private final AtomicInteger reportsStarted = new AtomicInteger();

    @BeforeEach
    void setUp() {
        store = new DataStore();
        manager = new SectionManager(store, new TimetableConflictChecker());
        oop = manager.createCourse("BLM2012", "Object Oriented Programming", 4, 2);
        fall = new Semester("2026-2027 Fall", LocalDate.now().minusDays(5), LocalDate.now().plusDays(15));
        spring = new Semester("2026-2027 Spring", LocalDate.now().plusDays(60), LocalDate.now().plusDays(80));
        store.getSemesters().add(fall);
        store.getSemesters().add(spring);
        d101 = manager.createClassroom("D101", 60, "EEF");
    }

    @AfterEach
    void releaseReportThread() {
        release.countDown();
    }

    private ReportGenerator generator() {
        return new ReportGenerator(store, 0);
    }

    // A generator whose report thread stops right after the snapshot until release is counted down.
    private ReportGenerator pausingGenerator() {
        return new ReportGenerator(store, 0, () -> {
            reportsStarted.incrementAndGet();
            snapshotTaken.countDown();
            try {
                release.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
    }

    private static TimeSlot slot(DayOfWeek day, int startHour, int startMinute, int endHour, int endMinute) {
        return new TimeSlot(day, LocalTime.of(startHour, startMinute), LocalTime.of(endHour, endMinute));
    }

    // Creates a section and sets its time slots through updateSection.
    private Section section(String id, Semester semester, String instructor, int quota, TimeSlot... slots) {
        Section section = manager.createSection(id, oop, semester, instructor, quota);
        Section request = new Section(id, oop, semester, instructor, quota);
        request.setTimeSlots(List.of(slots));
        manager.updateSection(request);
        return section;
    }

    private static Report await(CompletableFuture<Report> future) throws Exception {
        return future.get(5, TimeUnit.SECONDS);
    }

    private static SemesterReport only(Report report) {
        assertEquals(1, report.semesters().size());
        return report.semesters().get(0);
    }

    @Test
    void sectionOccupancy_countsEnrolledAndQuota() throws Exception {
        Section a = section("A", fall, "Instructor", 30, slot(DayOfWeek.MON, 9, 0, 11, 0));
        a.setEnrolledCount(25);

        SectionOccupancy row = only(await(generator().generateReportAsync())).sections().get(0);

        assertEquals(new SectionOccupancy("A", "BLM2012", 25, 30), row);
        assertEquals(25.0 / 30, row.rate(), 1e-9);
    }

    @Test
    void classroomOccupancy_sumsWeeklyMinutesOutOf50Hours() throws Exception {
        manager.createClassroom("E202", 40, "EEF");
        Section a = section("A", fall, "Instructor", 30, slot(DayOfWeek.MON, 9, 0, 11, 0));
        Section b = section("B", fall, "Instructor", 30, slot(DayOfWeek.TUE, 13, 0, 15, 0));
        manager.assignClassroom(a, d101);
        manager.assignClassroom(b, d101);

        List<ClassroomOccupancy> rows = only(await(generator().generateReportAsync())).classrooms();

        assertEquals(List.of(
                new ClassroomOccupancy("D101", "EEF", 240, WEEK_MINUTES),
                new ClassroomOccupancy("E202", "EEF", 0, WEEK_MINUTES)), rows);
        assertEquals(0.08, rows.get(0).rate(), 1e-9);
    }

    @Test
    void instructorLoad_sumsSectionsStudentsAndHours_andGroupsMissingInstructor() throws Exception {
        Section a = section("A", fall, "Ayse Hoca", 30, slot(DayOfWeek.MON, 9, 0, 11, 0));
        Section b = section("B", fall, "Ayse Hoca", 30, slot(DayOfWeek.WED, 14, 0, 15, 30));
        section("C", fall, null, 30, slot(DayOfWeek.FRI, 9, 0, 10, 0));
        a.setEnrolledCount(10);
        b.setEnrolledCount(20);

        List<InstructorLoad> rows = only(await(generator().generateReportAsync())).instructors();

        assertEquals(List.of(
                new InstructorLoad("(unassigned)", 1, 0, 60),
                new InstructorLoad("Ayse Hoca", 2, 30, 210)), rows);
    }

    @Test
    void semesters_areCountedSeparately() throws Exception {
        Section fallSection = section("F", fall, "Instructor", 30, slot(DayOfWeek.MON, 9, 0, 11, 0));
        Section springSection = section("S", spring, "Instructor", 30, slot(DayOfWeek.MON, 9, 0, 11, 0));
        manager.assignClassroom(fallSection, d101);
        manager.assignClassroom(springSection, d101);

        Report report = await(generator().generateReportAsync());

        assertEquals(2, report.semesters().size());
        for (SemesterReport semester : report.semesters()) {
            assertEquals(120, semester.classrooms().get(0).usedMinutes());
            assertTrue(semester.conflicts().isEmpty());
        }
    }

    @Test
    void classroomConflict_madeAroundSectionManager_isReported() throws Exception {
        Section a = section("A", fall, "Instructor", 30, slot(DayOfWeek.MON, 9, 0, 11, 0));
        Section b = section("B", fall, "Instructor", 30, slot(DayOfWeek.MON, 10, 0, 12, 0));
        // setters skip SectionManager's conflict check
        a.setClassroom(d101);
        b.setClassroom(d101);

        List<ClassroomConflict> conflicts = only(await(generator().generateReportAsync())).conflicts();

        assertEquals(List.of(new ClassroomConflict("D101", "EEF", "A", "B")), conflicts);
    }

    @Test
    void generateReportAsync_returnsBeforeTheReportIsDone() throws Exception {
        section("A", fall, "Instructor", 30, slot(DayOfWeek.MON, 9, 0, 11, 0));
        ReportGenerator generator = pausingGenerator();

        CompletableFuture<Report> future = generator.generateReportAsync();

        assertTrue(snapshotTaken.await(5, TimeUnit.SECONDS));
        assertFalse(future.isDone());
        release.countDown();
        assertEquals(1, await(future).semesters().size());
    }

    @Test
    void thirdStart_whileOneRunsAndOneWaits_getsTheWaitingReport() throws Exception {
        section("A", fall, "Instructor", 30, slot(DayOfWeek.MON, 9, 0, 11, 0));
        ReportGenerator generator = pausingGenerator();

        CompletableFuture<Report> first = generator.generateReportAsync();
        assertTrue(snapshotTaken.await(5, TimeUnit.SECONDS));
        CompletableFuture<Report> second = generator.generateReportAsync();
        CompletableFuture<Report> third = generator.generateReportAsync();

        assertNotSame(first, second);
        assertSame(second, third);
        release.countDown();
        await(first);
        await(second);
        assertEquals(2, reportsStarted.get());
    }

    @Test
    void changeAfterSnapshot_doesNotChangeTheReport() throws Exception {
        section("A", fall, "Instructor", 30, slot(DayOfWeek.MON, 9, 0, 11, 0));
        ReportGenerator generator = pausingGenerator();

        CompletableFuture<Report> future = generator.generateReportAsync();
        assertTrue(snapshotTaken.await(5, TimeUnit.SECONDS));
        Section change = new Section("A", oop, fall, "Instructor", 40);
        change.setTimeSlots(List.of(slot(DayOfWeek.MON, 9, 0, 11, 0)));
        manager.updateSection(change);
        release.countDown();

        assertEquals(30, only(await(future)).sections().get(0).quota());
        assertEquals(40, only(await(generator.generateReportAsync())).sections().get(0).quota());
    }

    @Test
    void startAfterReportIsDone_makesANewReport() throws Exception {
        section("A", fall, "Instructor", 30, slot(DayOfWeek.MON, 9, 0, 11, 0));
        ReportGenerator generator = pausingGenerator();
        release.countDown();

        CompletableFuture<Report> first = generator.generateReportAsync();
        await(first);
        CompletableFuture<Report> second = generator.generateReportAsync();
        await(second);

        assertNotSame(first, second);
        assertEquals(2, reportsStarted.get());
    }
}
