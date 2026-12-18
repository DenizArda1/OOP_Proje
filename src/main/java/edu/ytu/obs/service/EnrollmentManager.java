package edu.ytu.obs.service;

import edu.ytu.obs.model.Enrollment;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Student;
import edu.ytu.obs.persistence.DataStore;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML service stub generated
public class EnrollmentManager {
    private final DataStore dataStore;
    private final PrerequisiteChecker prerequisiteChecker;
    private final TimetableConflictChecker conflictChecker;

    public EnrollmentManager(DataStore dataStore,
                             PrerequisiteChecker prerequisiteChecker,
                             TimetableConflictChecker conflictChecker) {
        this.dataStore = dataStore;
        this.prerequisiteChecker = prerequisiteChecker;
        this.conflictChecker = conflictChecker;
    }

    public Enrollment enroll(Student student, Section section) {
        throw new UnsupportedOperationException("TODO (Kisi 1): Thread-safe enrollment with per-section lock");
    }

    public Enrollment enrollUnsynchronized(Student student, Section section) {
        throw new UnsupportedOperationException("TODO (Kisi 1): Unsynchronized enrollment for Scenario 1 simulation");
    }

    public void drop(Student student, Section section) {
        throw new UnsupportedOperationException("TODO (Kisi 1): Drop enrollment and decrement count");
    }
}
