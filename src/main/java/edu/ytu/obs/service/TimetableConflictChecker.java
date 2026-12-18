package edu.ytu.obs.service;

import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Student;

import java.util.List;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML service stub generated
public class TimetableConflictChecker {

    public boolean hasStudentConflict(Student student, Section candidate) {
        throw new UnsupportedOperationException("TODO (Kisi 2): Check overlapping slots for student");
    }

    public boolean hasClassroomConflict(Section candidate, List<Section> allSections) {
        throw new UnsupportedOperationException("TODO (Kisi 2): Check double-booking for classroom");
    }
}
