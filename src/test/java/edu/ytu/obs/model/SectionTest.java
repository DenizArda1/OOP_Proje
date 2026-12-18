package edu.ytu.obs.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

// AI: Claude Code (Sonnet 5.5) — reviewed by Berrak Başak, 19.12.2026 — Corrected after review: added the setEnrolledCount() test (negative rejected, zero and positive accepted); wrote Section tests for the cases selected by Berrak Başak: timeSlots null/copy/add/read-only, quota validation (negative, below/equal enrolledCount), null course/semester
class SectionTest {

    private Course course;
    private Semester semester;
    private Section section;

    @BeforeEach
    void setUp() {
        course = new Course("BLM2012", "Object Oriented Programming", 4, 2);
        semester = new Semester("2026-Fall", LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 15));
        section = new Section("BLM2012-1", course, semester, "Dr. Yildiz", 30);
    }

    private static TimeSlot slot(DayOfWeek day, String start, String end) {
        return new TimeSlot(day, LocalTime.parse(start), LocalTime.parse(end));
    }

    @Test
    void setTimeSlots_null_throws() {
        assertThrows(IllegalArgumentException.class, () -> section.setTimeSlots(null));
    }

    @Test
    void setTimeSlots_copiesTheGivenList() {
        List<TimeSlot> source = new ArrayList<>(List.of(slot(DayOfWeek.MON, "09:00", "11:00")));
        section.setTimeSlots(source);
        source.add(slot(DayOfWeek.TUE, "09:00", "11:00"));
        assertEquals(1, section.getTimeSlots().size());
    }

    @Test
    void addTimeSlot_nullIsRejected_duplicateIsNotAddedTwice() {
        assertThrows(IllegalArgumentException.class, () -> section.addTimeSlot(null));
        section.addTimeSlot(slot(DayOfWeek.MON, "09:00", "11:00"));
        section.addTimeSlot(slot(DayOfWeek.MON, "09:00", "11:00"));
        assertEquals(1, section.getTimeSlots().size());
    }

    @Test
    void getTimeSlots_returnedListIsReadOnly() {
        assertThrows(UnsupportedOperationException.class,
                () -> section.getTimeSlots().add(slot(DayOfWeek.MON, "09:00", "11:00")));
    }

    @Test
    void setQuota_negative_throws() {
        assertThrows(IllegalArgumentException.class, () -> section.setQuota(-1));
    }

    @Test
    void setQuota_belowEnrolledCount_throwsAndKeepsOldQuota() {
        section.setEnrolledCount(20);
        assertThrows(IllegalArgumentException.class, () -> section.setQuota(19));
        assertEquals(30, section.getQuota());
    }

    @Test
    void setQuota_equalToEnrolledCount_isAccepted() {
        section.setEnrolledCount(20);
        assertDoesNotThrow(() -> section.setQuota(20));
        assertEquals(20, section.getQuota());
    }

    @Test
    void setEnrolledCount_negativeThrows_zeroAndPositiveAccepted() {
        assertThrows(IllegalArgumentException.class, () -> section.setEnrolledCount(-1));
        assertDoesNotThrow(() -> section.setEnrolledCount(0));
        assertDoesNotThrow(() -> section.setEnrolledCount(25));
        assertEquals(25, section.getEnrolledCount());
    }

    @Test
    void constructor_nullCourseOrSemester_throws() {
        assertThrows(IllegalArgumentException.class,
                () -> new Section("S1", null, semester, "Dr. Yildiz", 30));
        assertThrows(IllegalArgumentException.class,
                () -> new Section("S1", course, null, "Dr. Yildiz", 30));
    }
}
