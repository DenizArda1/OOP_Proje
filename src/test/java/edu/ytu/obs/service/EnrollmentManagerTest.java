package edu.ytu.obs.service;

import edu.ytu.obs.exception.EnrollmentException;
import edu.ytu.obs.exception.QuotaExceededException;
import edu.ytu.obs.exception.SectionNotFoundException;
import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.Enrollment;
import edu.ytu.obs.model.EnrollmentStatus;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.Student;
import edu.ytu.obs.persistence.DataStore;
import edu.ytu.obs.persistence.FilePersistenceManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 19.12.2026 — Added defect-driven test verifying drop() on concurrently removed section and defensive copy on Student.setCurrentEnrollments
class EnrollmentManagerTest {

    private DataStore dataStore;
    private EnrollmentManager enrollmentManager;
    private Semester openSemester;
    private Course sampleCourse;

    @BeforeEach
    void setUp() {
        dataStore = new DataStore();
        PrerequisiteChecker prerequisiteChecker = new PrerequisiteChecker();
        enrollmentManager = new EnrollmentManager(dataStore, prerequisiteChecker, new TimetableConflictChecker());
        openSemester = new Semester(
                "2026-2027 Fall",
                LocalDate.now().minusDays(3),
                LocalDate.now().plusDays(10)
        );
        sampleCourse = new Course("BLM2012", "Object Oriented Programming", 4, 2);
        dataStore.getSemesters().add(openSemester);
        dataStore.getCourses().add(sampleCourse);
    }

    @Test
    void drop_98StudentsInQuota100SectionOneDrops_decreasesCountTo97AndMarksDropped() {
        // 1a) Quota 100 section with 98 enrolled students -> 1 student drops -> count becomes 97 and status DROPPED
        Section section = new Section("BLM2012-1", sampleCourse, openSemester, "Dr. Yildiz", 100);
        dataStore.getSections().add(section);

        List<Student> students = createStudents(98);
        Enrollment firstEnrollment = null;
        for (int i = 0; i < students.size(); i++) {
            Enrollment e = enrollmentManager.enroll(students.get(i), section);
            if (i == 0) {
                firstEnrollment = e;
            }
        }
        assertEquals(98, section.getEnrolledCount());

        enrollmentManager.drop(students.get(0), section);

        assertEquals(97, section.getEnrolledCount());
        assertEquals(EnrollmentStatus.DROPPED, firstEnrollment.getStatus());
    }

    @Test
    void drop_studentNotEnrolledInSection_throwsEnrollmentException() {
        // 1b) Attempting to drop a section with no active enrollment throws EnrollmentException
        Section section = new Section("BLM2012-1", sampleCourse, openSemester, "Dr. Yildiz", 100);
        dataStore.getSections().add(section);
        Student unenrolledStudent = new Student("22019999", "Burak", "Yilmaz", "1234", 2);

        assertThrows(EnrollmentException.class,
                () -> enrollmentManager.drop(unenrolledStudent, section));
    }

    @Test
    void enroll_fullSectionWithQuota120_throwsQuotaExceededException() {
        // 2) Quota 120 section filled to 120 -> 121st student receives QuotaExceededException
        Section section = new Section("BLM2012-2", sampleCourse, openSemester, "Dr. Demir", 120);
        dataStore.getSections().add(section);

        List<Student> students = createStudents(121);
        for (int i = 0; i < 120; i++) {
            enrollmentManager.enroll(students.get(i), section);
        }
        assertEquals(120, section.getEnrolledCount());

        assertThrows(QuotaExceededException.class,
                () -> enrollmentManager.enroll(students.get(120), section));
        assertEquals(120, section.getEnrolledCount());
    }

    @Test
    void enroll_nonExistentSection_throwsSectionNotFoundException() {
        // 3) Section not registered in DataStore throws SectionNotFoundException
        Section unregisteredSection = new Section("GHOST-99", sampleCourse, openSemester, "Unknown", 30);
        Student student = new Student("22011001", "Deniz", "Sanal", "1234", 2);

        assertThrows(SectionNotFoundException.class,
                () -> enrollmentManager.enroll(student, unregisteredSection));
    }

    @Test
    void enroll_concurrent200StudentsIntoQuota60Section_enrollsExactly60() throws InterruptedException {
        // 4) 200 student threads simultaneously try to enroll into a 60-quota section
        Section section = new Section("BLM2012-SIM", sampleCourse, openSemester, "Dr. Arslan", 60);
        dataStore.getSections().add(section);

        int threadCount = 200;
        List<Student> students = createStudents(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger quotaRejectedCount = new AtomicInteger(0);
        AtomicInteger unexpectedErrors = new AtomicInteger(0);

        for (Student student : students) {
            Thread thread = new Thread(() -> {
                readyLatch.countDown();
                try {
                    startGate.await();
                    enrollmentManager.enroll(student, section);
                    successCount.incrementAndGet();
                } catch (QuotaExceededException ex) {
                    quotaRejectedCount.incrementAndGet();
                } catch (Throwable t) {
                    unexpectedErrors.incrementAndGet();
                } finally {
                    doneLatch.countDown();
                }
            });
            thread.start();
        }

        readyLatch.await(5, TimeUnit.SECONDS);
        startGate.countDown(); // Release all 200 threads simultaneously
        assertTrue(doneLatch.await(10, TimeUnit.SECONDS), "All 200 enrollment threads must finish without deadlock");

        assertEquals(0, unexpectedErrors.get());
        assertEquals(60, successCount.get());
        assertEquals(140, quotaRejectedCount.get());
        assertEquals(60, section.getEnrolledCount());
        assertEquals(60, dataStore.getEnrollments().size());
    }

    @Test
    void drop_removedSectionAndExternalEnrollmentListMutation_enforcesConsistency() {
        // Defect-driven test added after review: drop() re-verifies section in DataStore inside lock,
        // and Student.setCurrentEnrollments defends against external list mutation
        Section section = new Section("BLM2012-DEL", sampleCourse, openSemester, "Dr. Yildiz", 30);
        dataStore.getSections().add(section);
        Student student = new Student("22011001", "Deniz", "Sanal", "1234", 2);
        Enrollment enrollment = enrollmentManager.enroll(student, section);

        List<Enrollment> externalCopy = new ArrayList<>(List.of(enrollment));
        student.setCurrentEnrollments(externalCopy);
        externalCopy.clear(); // External clear must not wipe student's internal enrollments
        assertEquals(1, student.getCurrentEnrollments().size());

        // Simulate section deletion from DataStore before drop completes
        dataStore.getSections().remove(section);
        assertThrows(SectionNotFoundException.class, () -> enrollmentManager.drop(student, section));
    }

    @Test
    void dataStore_concurrentIterationDuringEnrollmentAndSetterReplacement_remainsThreadSafe() throws InterruptedException {
        // Verifies DataStore collections remain CopyOnWriteArrayList even after setter calls,
        // and concurrent readers iterating getEnrollments() during writes never throw ConcurrentModificationException
        dataStore.setCourses(new ArrayList<>(List.of(sampleCourse)));
        assertInstanceOf(CopyOnWriteArrayList.class, dataStore.getCourses());
        assertInstanceOf(CopyOnWriteArrayList.class, dataStore.getEnrollments());

        Section section = new Section("BLM2012-TS", sampleCourse, openSemester, "Dr. Yildiz", 80);
        dataStore.getSections().add(section);
        List<Student> students = createStudents(80);

        AtomicBoolean readerFailed = new AtomicBoolean(false);
        AtomicBoolean writingDone = new AtomicBoolean(false);

        Thread readerThread = new Thread(() -> {
            while (!writingDone.get()) {
                try {
                    for (Enrollment e : dataStore.getEnrollments()) {
                        if (e.getStatus() == null) {
                            readerFailed.set(true);
                        }
                    }
                } catch (Throwable t) {
                    readerFailed.set(true);
                }
            }
        });
        readerThread.start();

        for (Student s : students) {
            enrollmentManager.enroll(s, section);
        }
        writingDone.set(true);
        readerThread.join(3000);

        assertFalse(readerFailed.get(), "Concurrent snapshot iteration over DataStore must not fail");
        assertEquals(80, dataStore.getEnrollments().size());
    }

    @Test
    void enroll_waitsWhilePersistenceWriteLockIsHeld_andCompletesAfterUnlock() throws InterruptedException {
        // Proves EnrollmentManager.enroll acquires FilePersistenceManager.getInstance().getRwLock().readLock()
        Section section = new Section("BLM2012-RW", sampleCourse, openSemester, "Dr. Yildiz", 30);
        dataStore.getSections().add(section);
        Student student = new Student("22011099", "Deniz", "Sanal", "hash", 2);

        ReentrantReadWriteLock rwLock =
                (ReentrantReadWriteLock) FilePersistenceManager.getInstance().getRwLock();
        CountDownLatch writerAcquired = new CountDownLatch(1);
        CountDownLatch releaseWriter = new CountDownLatch(1);
        CountDownLatch enrollDone = new CountDownLatch(1);
        AtomicBoolean enrollCompleted = new AtomicBoolean(false);

        Thread writerThread = new Thread(() -> {
            Lock writeLock = rwLock.writeLock();
            writeLock.lock();
            try {
                writerAcquired.countDown();
                releaseWriter.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                writeLock.unlock();
            }
        }, "test-persistence-writer");
        writerThread.start();
        assertTrue(writerAcquired.await(5, TimeUnit.SECONDS));

        Thread enrollThread = new Thread(() -> {
            try {
                enrollmentManager.enroll(student, section);
                enrollCompleted.set(true);
            } finally {
                enrollDone.countDown();
            }
        }, "test-enrolling-student");
        enrollThread.start();

        // Wait deterministically until enrollThread is queued on the global persistence ReadWriteLock
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (!rwLock.hasQueuedThread(enrollThread) && System.nanoTime() < deadline) {
            Thread.sleep(5);
        }

        assertTrue(rwLock.hasQueuedThread(enrollThread), "enroll() must wait on persistence readLock while writeLock is held");
        assertFalse(enrollCompleted.get(), "enroll() must not complete while persistence writeLock is held");
        assertEquals(0, section.getEnrolledCount());

        // Release writeLock and verify enroll() immediately finishes
        releaseWriter.countDown();
        assertTrue(enrollDone.await(5, TimeUnit.SECONDS));
        writerThread.join(5000);

        assertTrue(enrollCompleted.get());
        assertEquals(1, section.getEnrolledCount());
    }

    @Test
    void enrollAndDrop_deletedSectionRecreatedWithSameId_rejectsStaleSectionInstance() {
        // Proves verifySectionExists checks reference identity (==) rather than sectionId equality
        Section oldInstance = new Section("BLM2012-01", sampleCourse, openSemester, "Dr. Old", 30);
        dataStore.getSections().add(oldInstance);

        // Remove old instance and register a brand-new Section object with the exact same sectionId
        dataStore.getSections().remove(oldInstance);
        Section newInstance = new Section("BLM2012-01", sampleCourse, openSemester, "Dr. New", 30);
        dataStore.getSections().add(newInstance);

        Student student = new Student("22011100", "Deniz", "Sanal", "hash", 2);

        // Enrolling with the deleted stale reference must fail even though sectionId matches newInstance
        assertThrows(SectionNotFoundException.class, () -> enrollmentManager.enroll(student, oldInstance));
        assertEquals(0, newInstance.getEnrolledCount());

        // Enrolling with the registered newInstance succeeds, while dropping via stale reference still fails
        enrollmentManager.enroll(student, newInstance);
        assertEquals(1, newInstance.getEnrolledCount());
        assertThrows(SectionNotFoundException.class, () -> enrollmentManager.drop(student, oldInstance));
        assertEquals(1, newInstance.getEnrolledCount());
    }

    @Test
    void drop_whenRegistrationClosed_throwsEnrollmentExceptionAndKeepsEnrollmentActive() {
        Section section = new Section("BLM2012-CL", sampleCourse, openSemester, "Dr. Yildiz", 30);
        dataStore.getSections().add(section);
        Student student = new Student("22011101", "Deniz", "Sanal", "hash", 2);

        Enrollment enrollment = enrollmentManager.enroll(student, section);
        assertEquals(1, section.getEnrolledCount());

        // Close registration window and verify drop() is rejected
        openSemester.setRegistrationStart(LocalDate.now().minusDays(10));
        openSemester.setRegistrationEnd(LocalDate.now().minusDays(1));

        assertThrows(EnrollmentException.class, () -> enrollmentManager.drop(student, section));
        assertEquals(1, section.getEnrolledCount());
        assertEquals(EnrollmentStatus.ACTIVE, enrollment.getStatus());
    }

    @Test
    void enrollUnsynchronized_concurrentThreadsIntoQuota15Section_demonstratesRaceCondition() throws InterruptedException {
        boolean raceObserved = false;
        for (int attempt = 0; attempt < 5 && !raceObserved; attempt++) {
            DataStore localStore = new DataStore();
            localStore.getSemesters().add(openSemester);
            localStore.getCourses().add(sampleCourse);
            Section section = new Section("BLM2012-UNSYNC", sampleCourse, openSemester, "Dr. Race", 15);
            localStore.getSections().add(section);

            EnrollmentManager unsyncManager = new EnrollmentManager(
                    localStore, new PrerequisiteChecker(), new TimetableConflictChecker());

            int threadCount = 80;
            CountDownLatch ready = new CountDownLatch(threadCount);
            CountDownLatch start = new CountDownLatch(1);
            CountDownLatch done = new CountDownLatch(threadCount);

            for (int i = 1; i <= threadCount; i++) {
                Student s = new Student(String.format("2299%04d", i), "S" + i, "L" + i, "pass", 2);
                localStore.getStudents().add(s);
                new Thread(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        unsyncManager.enrollUnsynchronized(s, section);
                    } catch (EnrollmentException | InterruptedException ignored) {
                    } finally {
                        done.countDown();
                    }
                }).start();
            }

            ready.await(5, TimeUnit.SECONDS);
            start.countDown();
            assertTrue(done.await(10, TimeUnit.SECONDS));

            int actualActive = localStore.getEnrollments().size();
            int reportedCount = section.getEnrolledCount();
            if (actualActive > section.getQuota() || reportedCount > section.getQuota() || reportedCount != actualActive) {
                raceObserved = true;
            }
        }
        assertTrue(raceObserved, "Unsynchronized concurrent enrollment must exhibit over-enrollment or lost updates");
    }

    private List<Student> createStudents(int count) {
        List<Student> list = new ArrayList<>(count);
        for (int i = 1; i <= count; i++) {
            Student s = new Student(String.format("2201%04d", i), "Student" + i, "Lastname" + i, "pass", 2);
            dataStore.getStudents().add(s);
            list.add(s);
        }
        return list;
    }
}
