package edu.ytu.obs.service;

import edu.ytu.obs.model.Classroom;
import edu.ytu.obs.model.Enrollment;
import edu.ytu.obs.model.EnrollmentStatus;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Student;
import edu.ytu.obs.model.TimeSlot;

import java.util.ArrayList;
import java.util.List;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML service stub generated
// AI: Claude Code (Sonnet 5.5) — reviewed by Berrak Başak, 19.12.2026 — Replaced boolean checks with findStudentConflicts/findClassroomConflicts returning conflicting sections
public class TimetableConflictChecker {

    // Returns the student's ACTIVE same-semester sections that overlap the candidate (no duplicates, never null).
    public List<Section> findStudentConflicts(Student student, Section candidate) {
        requireNotNull(student, "student");
        requireNotNull(candidate, "candidate");

        List<Section> conflicts = new ArrayList<>();
        for (Enrollment enrollment : student.getCurrentEnrollments()) {
            requireNotNull(enrollment, "enrollment");
            requireNotNull(enrollment.getStatus(), "enrollment status");
            Section existing = enrollment.getSection();
            requireNotNull(existing, "enrollment section");

            if (enrollment.getStatus() != EnrollmentStatus.ACTIVE) {
                continue;
            }
            if (!candidate.getSemester().equals(existing.getSemester())) {
                continue;
            }
            if (!conflicts.contains(existing) && hasOverlappingSlots(candidate, existing)) {
                conflicts.add(existing);
            }
        }
        return conflicts;
    }

    // Returns sections with the same semester and classroom that overlap the candidate; any null throws IllegalArgumentException.
    public List<Section> findClassroomConflicts(Section candidate, List<Section> allSections) {
        requireNotNull(candidate, "candidate");
        requireNotNull(allSections, "allSections");
        Classroom candidateRoom = candidate.getClassroom();
        requireNotNull(candidateRoom, "candidate classroom");

        List<Section> conflicts = new ArrayList<>();
        for (Section other : allSections) {
            requireNotNull(other, "section in allSections");
            if (other.equals(candidate)) {
                continue;
            }
            requireNotNull(other.getClassroom(), "classroom of section " + other.getSectionId());

            if (!candidate.getSemester().equals(other.getSemester())) {
                continue;
            }
            if (!candidateRoom.equals(other.getClassroom())) {
                continue;
            }
            if (!conflicts.contains(other) && hasOverlappingSlots(candidate, other)) {
                conflicts.add(other);
            }
        }
        return conflicts;
    }

    // True if any time slot of a overlaps with any time slot of b.
    private static boolean hasOverlappingSlots(Section a, Section b) {
        for (TimeSlot slotA : a.getTimeSlots()) {
            for (TimeSlot slotB : b.getTimeSlots()) {
                if (slotA.overlapsWith(slotB)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void requireNotNull(Object value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + " must not be null");
        }
    }
}
