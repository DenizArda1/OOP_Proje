package edu.ytu.obs.service;

import edu.ytu.obs.exception.EnrollmentException;
import edu.ytu.obs.exception.QuotaExceededException;
import edu.ytu.obs.exception.SectionNotFoundException;
import edu.ytu.obs.model.Enrollment;
import edu.ytu.obs.model.EnrollmentStatus;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.Student;
import edu.ytu.obs.persistence.DataStore;
import edu.ytu.obs.persistence.FilePersistenceManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.LockSupport;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 22.12.2026 — Corrected after review: enforced reference identity (==) on Section lookup and blocked drop() when the section's semester registration period is closed
public class EnrollmentManager {
    private final DataStore dataStore;
    private final PrerequisiteChecker prerequisiteChecker;
    private final TimetableConflictChecker conflictChecker;

    public EnrollmentManager(DataStore dataStore,
                             PrerequisiteChecker prerequisiteChecker,
                             TimetableConflictChecker conflictChecker) {
        this.dataStore = Objects.requireNonNull(dataStore, "dataStore cannot be null");
        this.prerequisiteChecker = Objects.requireNonNull(prerequisiteChecker, "prerequisiteChecker cannot be null");
        this.conflictChecker = Objects.requireNonNull(conflictChecker, "conflictChecker cannot be null");
    }

    /**
     * Thread-safe enrollment using strict global hierarchical lock ordering:
     * Level 1: FilePersistenceManager.getInstance().getRwLock().readLock()
     * Level 2: Student monitor
     * Level 3: Section ReentrantLock
     * Never calls saveAll/loadAll while holding the read lock.
     */
    public Enrollment enroll(Student student, Section section) {
        Objects.requireNonNull(student, "student cannot be null");
        if (section == null) {
            throw new SectionNotFoundException("Section cannot be null");
        }

        Lock readLock = FilePersistenceManager.getInstance().getRwLock().readLock();
        readLock.lock();
        try {
            verifySectionExists(section);

            synchronized (student) {
                ReentrantLock sectionLock = section.getLock();
                sectionLock.lock();
                try {
                    verifySectionExists(section);
                    prerequisiteChecker.checkEligibility(student, section);
                    verifyNoTimetableConflict(student, section);

                    if (section.isFull()) {
                        throw new QuotaExceededException(
                                "Section " + section.getSectionId() + " is full (quota: " + section.getQuota() + ")");
                    }

                    section.setEnrolledCount(section.getEnrolledCount() + 1);
                    Enrollment enrollment = new Enrollment(
                            UUID.randomUUID().toString(),
                            student,
                            section,
                            LocalDateTime.now(),
                            EnrollmentStatus.ACTIVE
                    );

                    student.getCurrentEnrollments().add(enrollment);
                    dataStore.getEnrollments().add(enrollment);
                    return enrollment;
                } finally {
                    sectionLock.unlock();
                }
            }
        } finally {
            readLock.unlock();
        }
    }

    /**
     * Deliberately unsynchronized enrollment path for Scenario 1 simulation when synchronization is disabled.
     * Skips persistence readLock, Student monitor, and Section ReentrantLock so concurrent check-then-act and
     * read-modify-write race conditions (over-enrollment and lost updates) become observable.
     */
    public Enrollment enrollUnsynchronized(Student student, Section section) {
        Objects.requireNonNull(student, "student cannot be null");
        if (section == null) {
            throw new SectionNotFoundException("Section cannot be null");
        }
        verifySectionExists(section);

        prerequisiteChecker.checkEligibility(student, section);
        verifyNoTimetableConflict(student, section);

        // Unsynchronized check-then-act on quota
        if (section.isFull()) {
            throw new QuotaExceededException(
                    "Section " + section.getSectionId() + " is full (quota: " + section.getQuota() + ")");
        }

        // Realistic check-to-write gap without Section lock: allows concurrent threads that simultaneously
        // observed isFull() == false to proceed and cause observable over-enrollment and/or lost updates.
        LockSupport.parkNanos(1_200_000L);
        Enrollment enrollment = new Enrollment(
                UUID.randomUUID().toString(),
                student,
                section,
                LocalDateTime.now(),
                EnrollmentStatus.ACTIVE
        );
        int observedCount = section.getEnrolledCount();
        Thread.yield();
        section.setEnrolledCount(observedCount + 1);

        student.getCurrentEnrollments().add(enrollment);
        dataStore.getEnrollments().add(enrollment);
        return enrollment;
    }

    /**
     * Thread-safe drop using the same global hierarchical lock ordering:
     * persistence readLock -> Student monitor -> Section ReentrantLock.
     */
    public void drop(Student student, Section section) {
        Objects.requireNonNull(student, "student cannot be null");
        if (section == null) {
            throw new SectionNotFoundException("Section cannot be null");
        }

        Lock readLock = FilePersistenceManager.getInstance().getRwLock().readLock();
        readLock.lock();
        try {
            verifySectionExists(section);

            synchronized (student) {
                ReentrantLock sectionLock = section.getLock();
                sectionLock.lock();
                try {
                    verifySectionExists(section);
                    Semester semester = section.getSemester();
                    if (semester == null || !semester.isRegistrationOpen()) {
                        throw new EnrollmentException("Registration is currently closed for the section's semester");
                    }

                    Enrollment activeEnrollment = findActiveEnrollment(student, section);
                    if (activeEnrollment == null) {
                        throw new EnrollmentException(
                                "Student " + student.getStudentId()
                                        + " has no active enrollment in section " + section.getSectionId());
                    }

                    activeEnrollment.setStatus(EnrollmentStatus.DROPPED);
                    section.setEnrolledCount(Math.max(0, section.getEnrolledCount() - 1));
                } finally {
                    sectionLock.unlock();
                }
            }
        } finally {
            readLock.unlock();
        }
    }

    private void verifyNoTimetableConflict(Student student, Section candidate) {
        List<Section> conflicts = conflictChecker.findStudentConflicts(student, candidate);
        if (!conflicts.isEmpty()) {
            String conflictingIds = conflicts.stream()
                    .map(Section::getSectionId)
                    .collect(Collectors.joining(", "));
            throw new EnrollmentException(
                    "Timetable conflict detected for section " + candidate.getSectionId()
                            + " with enrolled section(s): " + conflictingIds);
        }
    }

    private void verifySectionExists(Section section) {
        for (Section registered : dataStore.getSections()) {
            if (registered == section) {
                return;
            }
        }
        throw new SectionNotFoundException(
                "Section does not exist in DataStore: " + section.getSectionId());
    }

    private Enrollment findActiveEnrollment(Student student, Section section) {
        for (Enrollment enrollment : student.getCurrentEnrollments()) {
            if (enrollment != null
                    && enrollment.getStatus() == EnrollmentStatus.ACTIVE
                    && enrollment.getSection() == section) {
                return enrollment;
            }
        }
        return null;
    }
}
