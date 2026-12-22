package edu.ytu.obs.service;

import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CompletableFuture;
import edu.ytu.obs.persistence.FilePersistenceManager;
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
// AI: Claude Code (Sonnet 5.5, 5.6) — reviewed by Berrak Başak, 22.12.2026 — semesters registered in setup; tests for invalid values, registered semester, deleted section count, affected students and key matching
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
        store.getSemesters().add(fall);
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
        manager.updateCourse(new Course("BLM2012", "x", 0, 1), "OOP", 5, 3);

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

    private Section withSlot(String id, int quota, DayOfWeek day) {
        Section request = new Section(id, oop, fall, "I", quota);
        request.addTimeSlot(new TimeSlot(day, LocalTime.of(9, 0), LocalTime.of(10, 0)));
        return request;
    }

    private Student enrolled(Section... sections) {
        Student student = new Student("1", "A", "B", "x", 2);
        store.getStudents().add(student);
        for (Section section : sections) {
            Enrollment enrollment = new Enrollment("E" + section.getSectionId(), student, section,
                    LocalDateTime.now(), EnrollmentStatus.ACTIVE);
            student.getCurrentEnrollments().add(enrollment);
            store.getEnrollments().add(enrollment);
        }
        return student;
    }

    // The constructor accepted a negative capacity, unlike SectionManager.createClassroom.
    @Test
    void classroomConstructor_negativeCapacity_throws() {
        assertThrows(IllegalArgumentException.class, () -> new Classroom("D101", -5, "EEF"));
    }

    // createSection accepted a Semester that is not in the store,
    // so the admin screen could never manage that section's registration period.
    @Test
    void createSection_unregisteredSemester_throws() {
        Semester ghost = new Semester("Ghost", null, null);
        assertThrows(IllegalArgumentException.class,
                () -> manager.createSection("S1", oop, ghost, "I", 10));
        assertTrue(store.getSections().isEmpty());
    }

    // The registered semester object must be the one the section holds.
    @Test
    void createSection_equalSemesterCopy_usesRegisteredObject() {
        Semester copy = new Semester(fall.getName(), null, null);
        Section section = manager.createSection("S1", oop, copy, "I", 10);
        assertTrue(section.getSemester() == fall);
    }

    // deleteSection dropped the enrollments but left the deleted
    // section object's enrolledCount at its old value, so a screen holding the object showed a stale count.
    @Test
    void deleteSection_resetsEnrolledCountOfDeletedSection() {
        Section section = manager.createSection("S1", oop, fall, "I", 10);
        Student student = new Student("1", "A", "B", "x", 2);
        section.setEnrolledCount(1);
        Enrollment enrollment = new Enrollment("E1", student, section, LocalDateTime.now(), EnrollmentStatus.ACTIVE);
        store.getEnrollments().add(enrollment);

        manager.deleteSection("S1");

        assertEquals(EnrollmentStatus.DROPPED, enrollment.getStatus());
        assertEquals(0, section.getEnrolledCount());
    }

    // Moving a section onto another lesson of an enrolled student told nobody.
    // The change is still accepted; staff are only told.
    @Test
    void updateSection_creatingStudentConflict_returnsTheStudent() {
        Section first = manager.createSection("S1", oop, fall, "I", 10);
        Section second = manager.createSection("S2", oop, fall, "I", 10);
        manager.updateSection(withSlot("S1", 10, DayOfWeek.MON));
        manager.updateSection(withSlot("S2", 10, DayOfWeek.TUE));
        Student student = enrolled(first, second);

        assertEquals(List.of(student), manager.updateSection(withSlot("S2", 10, DayOfWeek.MON)));
        assertEquals(DayOfWeek.MON, second.getTimeSlots().get(0).getDay());
    }

    // Raising a course's credits pushed students past the limit without any notice.
    @Test
    void updateCourse_pushingStudentOverLimit_returnsTheStudent() {
        Section section = manager.createSection("S1", oop, fall, "I", 10);
        Student student = enrolled(section);

        assertTrue(manager.updateCourse(oop, "OOP", 28, 2).isEmpty());
        assertEquals(List.of(student), manager.updateCourse(oop, "OOP", 29, 2));
    }

    // A rejected course update must not leave the new title behind.
    @Test
    void updateCourse_badTargetYear_changesNothing() {
        assertThrows(IllegalArgumentException.class, () -> manager.updateCourse(oop, "Changed", 4, 9));
        assertEquals("Object Oriented Programming", oop.getTitle());
    }

    // Keys differing only in case or outer spaces were accepted as new records.
    @Test
    void create_keyDifferingOnlyInCaseOrSpaces_isRejected() {
        manager.createSection("S1", oop, fall, "I", 10);

        assertThrows(IllegalArgumentException.class, () -> manager.createCourse(" blm2012", "T", 3, 2));
        assertThrows(IllegalArgumentException.class, () -> manager.createSection("s1 ", oop, fall, "I", 10));
        assertThrows(IllegalArgumentException.class, () -> manager.createClassroom("d101", 10, "eef "));
    }

    // updateSection stored the given semester object, so an unregistered one
    // was accepted and a registered section could end up with a copy the admin screen does not change.
    @Test
    void updateSection_semesterIsAlwaysTheRegisteredObject() {
        Section section = manager.createSection("S1", oop, fall, "I", 10);

        assertThrows(IllegalArgumentException.class, () -> manager.updateSection(
                new Section("S1", oop, new Semester("Ghost", null, null), "I", 10)));
        manager.updateSection(new Section("S1", oop, new Semester(fall.getName(), null, null), "I", 10));

        assertTrue(section.getSemester() == fall);
    }

    // AI: Claude Code (Opus 5.6) — reviewed by Berrak Başak, 22.12.2026 — Added the tests below
    // The enrollment has already read A's old time when staff move A onto B's time: staff must still be told.
    @Test
    void updateSection_duringEnrollmentIntoAnotherSection_stillReportsTheStudent() throws Exception {
        Section a = manager.createSection("A", oop, fall, null, 10);
        a.setTimeSlots(List.of(TimeSlot.parse("MON 09:00-11:00")));
        Section b = manager.createSection("B", manager.createCourse("OTHER1", "Other", 3, 2), fall, null, 10);
        b.setTimeSlots(List.of(TimeSlot.parse("TUE 09:00-11:00")));
        Semester open = store.getSemesters().get(store.getSemesters().indexOf(fall));
        manager.setRegistrationPeriod(open, LocalDate.now(), LocalDate.now());
        Student student = new Student("22011009", "Ali", "Veli", "pw", 4);
        PrerequisiteChecker noRules = new PrerequisiteChecker(List.of());
        new EnrollmentManager(store, noRules, new TimetableConflictChecker()).enroll(student, a);

        CountDownLatch checked = new CountDownLatch(1);
        CountDownLatch go = new CountDownLatch(1);
        TimetableConflictChecker pausing = new TimetableConflictChecker() {
            @Override
            public List<Section> findStudentConflicts(Student s, Section candidate) {
                List<Section> conflicts = super.findStudentConflicts(s, candidate);
                checked.countDown();
                try {
                    go.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return conflicts;
            }
        };
        CompletableFuture<Enrollment> enrolling = CompletableFuture.supplyAsync(
                () -> new EnrollmentManager(store, noRules, pausing).enroll(student, b));
        assertTrue(checked.await(5, TimeUnit.SECONDS));
        Section moved = new Section("A", oop, fall, null, 10);
        moved.setTimeSlots(List.of(TimeSlot.parse("TUE 09:00-11:00")));
        CompletableFuture<List<Student>> updating = CompletableFuture.supplyAsync(() -> manager.updateSection(moved));

        ReentrantReadWriteLock lock = (ReentrantReadWriteLock) FilePersistenceManager.getInstance().getRwLock();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (!lock.hasQueuedThreads() && !updating.isDone() && System.nanoTime() < deadline) {
            Thread.onSpinWait();
        }
        go.countDown();
        enrolling.get(5, TimeUnit.SECONDS);

        assertEquals(List.of(student), updating.get(5, TimeUnit.SECONDS));
    }

    // 20 credits in one semester and 9 in another break no limit; they were added up.
    @Test
    void updateCourse_creditsInOtherSemester_doNotCount() {
        Semester spring = manager.createSemester("Another Semester");
        Course big = manager.createCourse("BIG20", "Big", 20, 2);
        Course small = manager.createCourse("SMALL4", "Small", 4, 2);
        Student student = new Student("22011010", "Ali", "Veli", "pw", 2);
        for (Section s : List.of(manager.createSection("F1", big, fall, null, 10),
                manager.createSection("S1", small, spring, null, 10))) {
            Enrollment e = new Enrollment("E-" + s.getSectionId(), student, s, LocalDateTime.now(), EnrollmentStatus.ACTIVE);
            student.getCurrentEnrollments().add(e);
            store.getEnrollments().add(e);
        }

        assertTrue(manager.updateCourse(small, "Small", 9, 2).isEmpty());
        assertEquals(List.of(student), manager.updateCourse(small, "Small", 29, 2));
    }

    // courses.csv separates prerequisites with a semicolon, so such a course could not be loaded again.
    @Test
    void createCourse_codeWithSemicolon_isRejected() {
        assertThrows(IllegalArgumentException.class, () -> manager.createCourse("X;Y", "Title", 3, 1));
    }

    @Test
    void createSemester_isClosedUntilOpened_andDuplicateIsRejected() {
        Semester spring = manager.createSemester(" New Spring ");

        assertEquals("New Spring", spring.getName());
        assertFalse(spring.isRegistrationOpen());
        assertThrows(IllegalArgumentException.class, () -> manager.createSemester("new spring"));
        assertThrows(IllegalArgumentException.class, () -> manager.createSemester(" "));
    }

    @Test
    void unassignClassroom_freesTheRoomForAnotherSection() {
        Classroom room = manager.createClassroom("FREE1", 50, "EEF");
        Section a = manager.createSection("A", oop, fall, null, 10);
        Section b = manager.createSection("B", oop, fall, null, 10);
        a.setTimeSlots(List.of(TimeSlot.parse("MON 09:00-11:00")));
        b.setTimeSlots(List.of(TimeSlot.parse("MON 09:00-11:00")));
        manager.assignClassroom(a, room);
        assertThrows(IllegalArgumentException.class, () -> manager.assignClassroom(b, room));

        manager.unassignClassroom(a);

        assertNull(a.getClassroom());
        manager.assignClassroom(b, room);
    }
}
