package edu.ytu.obs.service;

import edu.ytu.obs.model.Classroom;
import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.persistence.DataStore;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML service stub generated
public class SectionManager {
    private final DataStore dataStore;
    private final TimetableConflictChecker conflictChecker;

    public SectionManager(DataStore dataStore, TimetableConflictChecker conflictChecker) {
        this.dataStore = dataStore;
        this.conflictChecker = conflictChecker;
    }

    public Section createSection(String id, Course course, Semester semester, String instructorName, int quota) {
        throw new UnsupportedOperationException("TODO (Kisi 2): Create and register section");
    }

    public void updateSection(Section section) {
        throw new UnsupportedOperationException("TODO (Kisi 2): Update section");
    }

    public void deleteSection(String sectionId) {
        throw new UnsupportedOperationException("TODO (Kisi 2): Delete section");
    }

    public void assignClassroom(Section section, Classroom classroom) {
        throw new UnsupportedOperationException("TODO (Kisi 2): Assign classroom with conflict/capacity checks");
    }
}
