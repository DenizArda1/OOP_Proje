package edu.ytu.obs.service;

import java.util.List;
import java.util.Locale;

// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — one semester's four report parts and their text
// AI: Claude Code (Opus 5.6) — reviewed by Berrak Başak, 22.12.2026 — Numbers look the same on every computer
public record SemesterReport(String semesterName,
                             List<SectionOccupancy> sections,
                             List<ClassroomOccupancy> classrooms,
                             List<InstructorLoad> instructors,
                             List<ClassroomConflict> conflicts) {

    public SemesterReport {
        sections = List.copyOf(sections);
        classrooms = List.copyOf(classrooms);
        instructors = List.copyOf(instructors);
        conflicts = List.copyOf(conflicts);
    }

    public String toText() {
        StringBuilder text = new StringBuilder("=== " + semesterName + " ===\n");
        text.append("-- Section occupancy --\n");
        for (SectionOccupancy s : sections) {
            text.append(String.format(Locale.US, "%s (%s): %d/%d (%.0f%%)%n",
                    s.sectionId(), s.courseCode(), s.enrolled(), s.quota(), s.rate() * 100));
        }
        text.append("-- Classroom weekly occupancy --\n");
        for (ClassroomOccupancy c : classrooms) {
            text.append(String.format(Locale.US, "%s-%s: %.1f/%.1f h (%.0f%%)%n",
                    c.building(), c.roomId(), c.usedMinutes() / 60.0, c.availableMinutes() / 60.0, c.rate() * 100));
        }
        text.append("-- Instructor load --\n");
        for (InstructorLoad i : instructors) {
            text.append(String.format(Locale.US, "%s: %d sections, %d students, %.1f h/week%n",
                    i.instructorName(), i.sectionCount(), i.studentCount(), i.teachingMinutes() / 60.0));
        }
        text.append("-- Classroom conflicts --\n");
        if (conflicts.isEmpty()) {
            text.append("none\n");
        }
        for (ClassroomConflict c : conflicts) {
            text.append(String.format(Locale.US, "%s-%s: %s and %s%n", c.building(), c.roomId(), c.sectionIdA(), c.sectionIdB()));
        }
        return text.append('\n').toString();
    }
}
