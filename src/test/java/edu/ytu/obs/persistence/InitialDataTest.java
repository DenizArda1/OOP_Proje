package edu.ytu.obs.persistence;

import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Student;
import edu.ytu.obs.rule.PrerequisiteCourseRule;
import edu.ytu.obs.exception.EnrollmentException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// AI: Claude Code (Sonnet 5.5) — reviewed by Berrak Başak, 21.12.2026 — checks the first-run demo data: counts, prerequisites, no double-booked rooms, conflicting and back-to-back sections, completed courses
class InitialDataTest {
    private DataStore store;

    @BeforeEach
    void seed() {
        store = new DataStore();
        InitialData.fill(store, LocalDate.of(2026, 12, 21));
    }

    private Course course(String code) {
        return store.getCourses().stream().filter(c -> c.getCourseCode().equals(code)).findFirst().orElseThrow();
    }

    private Section section(String id) {
        return store.getSections().stream().filter(s -> s.getSectionId().equals(id)).findFirst().orElseThrow();
    }

    private Student student(String id) {
        return store.getStudents().stream().filter(s -> s.getStudentId().equals(id)).findFirst().orElseThrow();
    }

    @Test
    void counts() {
        assertEquals(10, store.getCourses().size());
        assertEquals(3, store.getClassrooms().size());
        assertEquals(11, store.getSections().size());
        for (Course c : store.getCourses()) {
            assertTrue(store.getSections().stream().anyMatch(s -> s.getCourse().equals(c)), c.getCourseCode());
        }
    }

    @Test
    void prerequisites() {
        assertEquals(List.of(course("BLM2611")), course("BLM2022").getPrerequisites());
        assertEquals(List.of(course("BLM2642")), course("BLM2041").getPrerequisites());
        assertTrue(course("BLM2012").getPrerequisites().isEmpty());
        assertTrue(course("BLM2611").getPrerequisites().isEmpty());
        assertEquals(1, course("BLM1011").getTargetYear());
        assertEquals(3, course("BLM3041").getTargetYear());
    }

    @Test
    void quotaFitsClassroomAndNoRoomIsDoubleBooked() {
        for (Section a : store.getSections()) {
            assertTrue(a.getQuota() <= a.getClassroom().getCapacity(), a.getSectionId());
            for (Section b : store.getSections()) {
                if (a != b && a.getClassroom().equals(b.getClassroom())) {
                    for (var x : a.getTimeSlots()) {
                        for (var y : b.getTimeSlots()) {
                            assertFalse(x.overlapsWith(y), a.getSectionId() + " / " + b.getSectionId());
                        }
                    }
                }
            }
        }
        Set<String> ids = new HashSet<>();
        store.getSections().forEach(s -> assertTrue(ids.add(s.getSectionId())));
    }

    @Test
    void sectionsOfOneCourseHaveTheSameWeeklyHours() {
        for (Course c : store.getCourses()) {
            Set<Long> weeklyMinutes = new HashSet<>();
            store.getSections().stream().filter(s -> s.getCourse().equals(c)).forEach(s -> weeklyMinutes.add(
                    s.getTimeSlots().stream().mapToLong(t -> java.time.Duration.between(t.getStartHour(), t.getEndHour()).toMinutes()).sum()));
            assertEquals(1, weeklyMinutes.size(), c.getCourseCode());
        }
    }

    @Test
    void demoSections() {
        assertEquals(60, section("BLM2012-01").getQuota());
        assertEquals(2, section("BLM2521-01").getQuota());
        // same time, different rooms: conflict
        var conflictA = section("BLM2611-01");
        var conflictB = section("BLM2642-01");
        assertFalse(conflictA.getClassroom().equals(conflictB.getClassroom()));
        assertTrue(conflictA.getTimeSlots().get(0).overlapsWith(conflictB.getTimeSlots().get(0)));
        // back to back: no conflict
        var first = section("BLM2012-01").getTimeSlots().get(1);
        var second = section("BLM2011-01").getTimeSlots().get(0);
        assertEquals(first.getEndHour(), second.getStartHour());
        assertFalse(first.overlapsWith(second));
    }

    @Test
    void completedCoursesDecidePrerequisites() {
        PrerequisiteCourseRule rule = new PrerequisiteCourseRule();
        assertDoesNotThrow(() -> rule.validate(student("25011002"), section("BLM2022-01")));
        assertThrows(EnrollmentException.class, () -> rule.validate(student("25011002"), section("BLM2041-01")));
        assertThrows(EnrollmentException.class, () -> rule.validate(student("24011003"), section("BLM2022-01")));
        assertDoesNotThrow(() -> rule.validate(student("24011003"), section("BLM2041-01")));
        for (String id : List.of("26011001", "23011004")) {
            assertThrows(EnrollmentException.class, () -> rule.validate(student(id), section("BLM2022-01")));
            assertThrows(EnrollmentException.class, () -> rule.validate(student(id), section("BLM2041-01")));
        }
    }
}
