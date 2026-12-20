package edu.ytu.obs.service;

import edu.ytu.obs.exception.SectionNotFoundException;
import edu.ytu.obs.model.Classroom;
import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.DayOfWeek;
import edu.ytu.obs.model.Enrollment;
import edu.ytu.obs.model.EnrollmentStatus;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.Student;
import edu.ytu.obs.model.TimeSlot;
import edu.ytu.obs.persistence.DataStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 19.12.2026 — SectionManager tests selected by Berrak Başak
class SectionManagerTest {

    private DataStore store;
    private SectionManager manager;
    private Course oop;
    private Semester fall;
    private Classroom d101;

    @BeforeEach
    void setUp() {
        store = new DataStore();
        manager = new SectionManager(store, new TimetableConflictChecker());
        oop = manager.createCourse("BLM2012", "Object Oriented Programming", 4, 2);
        fall = new Semester("2026-2027 Fall", LocalDate.now().minusDays(5), LocalDate.now().plusDays(15));
        d101 = manager.createClassroom("D101", 60, "EEF");
    }

    // AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 19.12.2026 — Corrected after review: time slots set through updateSection, not setters
    // Time slots are set through updateSection, not on the registered section.
    private Section sectionAt(String id, TimeSlot slot) {
        Section section = manager.createSection(id, oop, fall, "Instructor", 30);
        Section request = new Section(id, oop, fall, "Instructor", 30);
        request.addTimeSlot(slot);
        manager.updateSection(request);
        return section;
    }

    private Section mondayMorningSection(String id) {
        return sectionAt(id, new TimeSlot(DayOfWeek.MON, LocalTime.of(9, 0), LocalTime.of(12, 0)));
    }

    @Test
    void createSection_duplicateId_isRejected() {
        manager.createSection("BLM2012-1", oop, fall, "Instructor", 30);

        assertThrows(IllegalArgumentException.class,
                () -> manager.createSection("BLM2012-1", oop, fall, "Other", 40));
        assertEquals(1, store.getSections().size());
    }

    @Test
    void deleteSection_dropsOnlyItsActiveEnrollments_andReturnsThem() {
        Section a = manager.createSection("A", oop, fall, "Instructor", 30);
        Section b = manager.createSection("B", oop, fall, "Instructor", 30);
        Student student = new Student("22011001", "Ali", "Veli", "pw", 2);
        Enrollment active = new Enrollment("E1", student, a, LocalDateTime.now(), EnrollmentStatus.ACTIVE);
        Enrollment alreadyDropped = new Enrollment("E2", student, a, LocalDateTime.now(), EnrollmentStatus.DROPPED);
        Enrollment otherSection = new Enrollment("E3", student, b, LocalDateTime.now(), EnrollmentStatus.ACTIVE);
        store.getEnrollments().addAll(List.of(active, alreadyDropped, otherSection));

        List<Enrollment> dropped = manager.deleteSection("A");

        assertEquals(List.of(active), dropped);
        assertEquals(EnrollmentStatus.DROPPED, active.getStatus());
        assertEquals(EnrollmentStatus.DROPPED, alreadyDropped.getStatus());
        assertEquals(EnrollmentStatus.ACTIVE, otherSection.getStatus());
        assertFalse(store.getSections().contains(a));
    }

    @Test
    void enroll_intoDeletedSection_throwsSectionNotFound() {
        Section a = manager.createSection("A", oop, fall, "Instructor", 30);
        manager.deleteSection("A");
        EnrollmentManager enrollmentManager =
                new EnrollmentManager(store, new PrerequisiteChecker(), new TimetableConflictChecker());
        Student student = new Student("22011001", "Ali", "Veli", "pw", 2);

        assertThrows(SectionNotFoundException.class, () -> enrollmentManager.enroll(student, a));
    }

    @Test
    void assignClassroom_smallerThanQuota_isRejected() {
        Section a = manager.createSection("A", oop, fall, "Instructor", 30);
        Classroom small = manager.createClassroom("D102", 10, "EEF");

        assertThrows(IllegalArgumentException.class, () -> manager.assignClassroom(a, small));
        assertNull(a.getClassroom());
    }

    @Test
    void assignClassroom_overlappingSectionInSameRoom_isRejected() {
        Section a = mondayMorningSection("A");
        manager.assignClassroom(a, d101);
        Section b = sectionAt("B", new TimeSlot(DayOfWeek.MON, LocalTime.of(10, 0), LocalTime.of(11, 0)));

        assertThrows(IllegalArgumentException.class, () -> manager.assignClassroom(b, d101));
        assertNull(b.getClassroom());
    }

    @Test
    void updateSection_courseChangeWithEnrollments_isRejectedAndChangesNothing() {
        Section a = manager.createSection("A", oop, fall, "Instructor", 30);
        a.setEnrolledCount(3);
        Course other = manager.createCourse("BLM2021", "Data Structures", 4, 2);
        Section request = new Section("A", other, fall, "New Instructor", 50);

        assertThrows(IllegalStateException.class, () -> manager.updateSection(request));
        assertEquals(oop, a.getCourse());
        assertEquals(30, a.getQuota());
        assertEquals("Instructor", a.getInstructorName());
    }

    @Test
    void updateSection_keepsEnrolledCountAndClassroom() {
        Section a = manager.createSection("A", oop, fall, "Instructor", 30);
        manager.assignClassroom(a, d101);
        a.setEnrolledCount(25);
        Section request = new Section("A", oop, fall, "Instructor", 40);

        manager.updateSection(request);

        assertEquals(40, a.getQuota());
        assertEquals(25, a.getEnrolledCount());
        assertSame(d101, a.getClassroom());
    }

    @Test
    void changeClassroomCapacity_belowASectionQuota_isRejected() {
        Section a = manager.createSection("A", oop, fall, "Instructor", 30);
        manager.assignClassroom(a, d101);

        assertThrows(IllegalArgumentException.class, () -> manager.changeClassroomCapacity(d101, 20));
        assertEquals(60, d101.getCapacity());
    }

    // Two admins assign the same room at the same time to overlapping sections: only one may succeed.
    @Test
    void assignClassroom_concurrentOverlappingAssignments_onlyOneSucceeds() throws InterruptedException {
        Section a = mondayMorningSection("A");
        Section b = mondayMorningSection("B");
        CountDownLatch startGate = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();

        Thread[] threads = new Thread[2];
        Section[] sections = {a, b};
        for (int i = 0; i < 2; i++) {
            Section section = sections[i];
            threads[i] = new Thread(() -> {
                try {
                    startGate.await();
                    manager.assignClassroom(section, d101);
                    succeeded.incrementAndGet();
                } catch (IllegalArgumentException e) {
                    rejected.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            threads[i].start();
        }
        startGate.countDown();
        for (Thread thread : threads) {
            thread.join(5000);
        }

        assertEquals(1, succeeded.get());
        assertEquals(1, rejected.get());
    }

    // AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 19.12.2026 — Corrected after review: added the course and classroom tests (up to updateSection_withTheRegisteredObject_isRejected)
    @Test
    void createClassroom_sameRoomAndBuilding_isRejected() {
        assertThrows(IllegalArgumentException.class, () -> manager.createClassroom("D101", 40, "EEF"));
        assertEquals(1, store.getClassrooms().size());
    }

    @Test
    void createCourse_duplicateCode_isRejected() {
        assertThrows(IllegalArgumentException.class, () -> manager.createCourse("BLM2012", "Other", 3, 1));
        assertEquals(1, store.getCourses().size());
    }

    // A same-code but separate Course object must not reach the section; it shares the registered one.
    @Test
    void createSection_withAnEqualCourseCopy_usesTheRegisteredCourse() {
        Course copy = new Course("BLM2012", "Object Oriented Programming", 3, 2);

        Section a = manager.createSection("A", copy, fall, "Instructor", 30);

        assertSame(oop, a.getCourse());
    }

    // An equal but separate object must not reach the section; it shares the registered one.
    @Test
    void assignClassroom_withAnEqualCopy_usesTheRegisteredClassroom() {
        Section a = manager.createSection("A", oop, fall, "Instructor", 30);

        manager.assignClassroom(a, new Classroom("D101", 60, "EEF"));

        assertSame(d101, a.getClassroom());
    }

    @Test
    void updateSection_withTheRegisteredObject_isRejected() {
        Section a = manager.createSection("A", oop, fall, "Instructor", 30);

        assertThrows(IllegalArgumentException.class, () -> manager.updateSection(a));
        assertSame(a, store.getSections().get(0));
    }

    // AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — tests for updateCourse, addPrerequisite and setRegistrationPeriod (to the end of the class)
    @Test
    void updateCourse_changesTheRegisteredCourse_andNegativeCreditsKeepTheOldValues() {
        manager.updateCourse(new Course("BLM2012", "x", 0, 0), "OOP", 5, 3);

        assertEquals("OOP", oop.getTitle());
        assertEquals(5, oop.getCredits());
        assertEquals(3, oop.getTargetYear());
        assertThrows(IllegalArgumentException.class, () -> manager.updateCourse(oop, "Bad", -1, 1));
        assertEquals("OOP", oop.getTitle());
        assertEquals(5, oop.getCredits());
    }

    @Test
    void addPrerequisite_cycleIsRejected() {
        Course intro = manager.createCourse("BLM1011", "Intro", 4, 1);
        manager.addPrerequisite(oop, intro);

        assertThrows(IllegalArgumentException.class, () -> manager.addPrerequisite(intro, oop));
        assertEquals(List.of(intro), oop.getPrerequisites());
        assertEquals(List.of(), intro.getPrerequisites());
    }

    @Test
    void setRegistrationPeriod_opensAndClosesTheRegisteredSemester() {
        store.getSemesters().add(fall);
        LocalDate today = LocalDate.now();

        manager.setRegistrationPeriod(fall, today.minusDays(10), today.minusDays(1));
        assertFalse(fall.isRegistrationOpen());
        manager.setRegistrationPeriod(fall, today, today.plusDays(30));
        assertEquals(today.plusDays(30), fall.getRegistrationEnd());
        assertTrue(fall.isRegistrationOpen());
    }

    @Test
    void setRegistrationPeriod_endBeforeStartOrUnknownSemester_isRejected() {
        store.getSemesters().add(fall);
        LocalDate start = fall.getRegistrationStart();
        LocalDate today = LocalDate.now();

        assertThrows(IllegalArgumentException.class,
                () -> manager.setRegistrationPeriod(fall, today, today.minusDays(1)));
        assertEquals(start, fall.getRegistrationStart());
        Semester unknown = new Semester("2027-2028 Spring", today, today);
        assertThrows(IllegalArgumentException.class,
                () -> manager.setRegistrationPeriod(unknown, today, today.plusDays(1)));
    }
}
