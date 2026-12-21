package edu.ytu.obs.gui;

import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.DayOfWeek;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.TimeSlot;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 21.12.2026 — Defect-driven test ensuring back-to-back sub-hour slots sharing an hour cell do not trigger false yellow conflict highlight
class MyTimetableViewTest {

    @Test
    void hasCellConflict_backToBackHalfHourSlotsInSameHourCell_returnsFalse() {
        Semester fall = new Semester("2026-2027 Fall", LocalDate.now().minusDays(5), LocalDate.now().plusDays(5));
        Course c1 = new Course("BLM2012", "OOP", 4, 2);
        Course c2 = new Course("BLM2021", "Data Structures", 4, 2);

        Section morning = new Section("BLM2012-1", c1, fall, "Dr. A", 40);
        morning.addTimeSlot(new TimeSlot(DayOfWeek.MON, LocalTime.of(9, 30), LocalTime.of(11, 30)));

        Section midday = new Section("BLM2021-1", c2, fall, "Dr. B", 40);
        midday.addTimeSlot(new TimeSlot(DayOfWeek.MON, LocalTime.of(11, 30), LocalTime.of(13, 30)));

        TimeSlot sharedElevenToTwelveCell = new TimeSlot(DayOfWeek.MON, LocalTime.of(11, 0), LocalTime.of(12, 0));

        assertFalse(MyTimetableView.hasCellConflict(List.of(morning, midday), sharedElevenToTwelveCell),
                "Back-to-back 09:30-11:30 and 11:30-13:30 slots sharing 11:00-12:00 cell must not be marked as conflict");
    }

    @Test
    void hasCellConflict_genuinelyOverlappingSubHourSlotsInCell_returnsTrue() {
        Semester fall = new Semester("2026-2027 Fall", LocalDate.now().minusDays(5), LocalDate.now().plusDays(5));
        Course c1 = new Course("BLM2012", "OOP", 4, 2);
        Course c2 = new Course("BLM2021", "Data Structures", 4, 2);

        Section first = new Section("BLM2012-1", c1, fall, "Dr. A", 40);
        first.addTimeSlot(new TimeSlot(DayOfWeek.MON, LocalTime.of(9, 30), LocalTime.of(11, 45)));

        Section second = new Section("BLM2021-1", c2, fall, "Dr. B", 40);
        second.addTimeSlot(new TimeSlot(DayOfWeek.MON, LocalTime.of(11, 30), LocalTime.of(13, 30)));

        TimeSlot elevenToTwelveCell = new TimeSlot(DayOfWeek.MON, LocalTime.of(11, 0), LocalTime.of(12, 0));

        assertTrue(MyTimetableView.hasCellConflict(List.of(first, second), elevenToTwelveCell),
                "Overlapping 09:30-11:45 and 11:30-13:30 slots must be marked as conflict in 11:00-12:00 cell");
    }
}
