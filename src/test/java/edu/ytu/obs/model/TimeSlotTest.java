package edu.ytu.obs.model;

import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// AI: Claude Code (Sonnet 5.5) — reviewed by Berrak Başak, 18.12.2026 — Wrote the TimeSlot tests for the cases selected by Berrak Başak: overlap (1 hour, partial, identical, contained), back-to-back, different day, symmetry, start-before-end validation, and equals/hashCode
// AI: Claude Code (Sonnet 5.5, 5.6) — reviewed by Berrak Başak, 22.12.2026 — null argument test added; the two setter tests removed with the setters
class TimeSlotTest {

    private static TimeSlot slot(DayOfWeek day, String start, String end) {
        return new TimeSlot(day, LocalTime.parse(start), LocalTime.parse(end));
    }

    // AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — Corrected after review: added the 08:00-18:00 range tests (up to overlapsWith_oneHourShared_returnsTrue)
    @Test
    void constructor_startBefore0800_isRejected() {
        assertThrows(IllegalArgumentException.class, () -> slot(DayOfWeek.MON, "07:00", "09:00"));
    }

    @Test
    void constructor_endAfter1800_isRejected() {
        assertThrows(IllegalArgumentException.class, () -> slot(DayOfWeek.MON, "17:00", "18:30"));
    }

    @Test
    void constructor_exactly0800To1800_isAccepted() {
        TimeSlot fullDay = slot(DayOfWeek.FRI, "08:00", "18:00");
        assertEquals(LocalTime.of(8, 0), fullDay.getStartHour());
        assertEquals(LocalTime.of(18, 0), fullDay.getEndHour());
    }

    @Test
    void overlapsWith_oneHourShared_returnsTrue() {
        TimeSlot a = slot(DayOfWeek.MON, "09:00", "11:00");
        TimeSlot b = slot(DayOfWeek.MON, "10:00", "12:00");
        assertTrue(a.overlapsWith(b));
    }

    @Test
    void overlapsWith_lessThanOneHourShared_returnsTrue() {
        // the shared range is only 10 minutes (10:20-10:30)
        TimeSlot a = slot(DayOfWeek.MON, "09:00", "10:30");
        TimeSlot b = slot(DayOfWeek.MON, "10:20", "11:30");
        assertTrue(a.overlapsWith(b));
    }

    @Test
    void overlapsWith_identicalRange_returnsTrue() {
        TimeSlot a = slot(DayOfWeek.TUE, "09:00", "10:00");
        TimeSlot b = slot(DayOfWeek.TUE, "09:00", "10:00");
        assertTrue(a.overlapsWith(b));
    }

    @Test
    void overlapsWith_oneInsideOther_returnsTrue() {
        TimeSlot outer = slot(DayOfWeek.WED, "09:00", "12:00");
        TimeSlot inner = slot(DayOfWeek.WED, "10:00", "11:00");
        assertTrue(outer.overlapsWith(inner));
        assertTrue(inner.overlapsWith(outer));
    }

    @Test
    void overlapsWith_backToBack_returnsFalse() {
        // per the spec: one ends at 10:00 and the other starts at 10:00, so they do not overlap
        TimeSlot first = slot(DayOfWeek.MON, "09:00", "10:00");
        TimeSlot second = slot(DayOfWeek.MON, "10:00", "11:00");
        assertFalse(first.overlapsWith(second));
        assertFalse(second.overlapsWith(first));
    }

    @Test
    void overlapsWith_differentDay_returnsFalse() {
        TimeSlot mon = slot(DayOfWeek.MON, "09:00", "11:00");
        TimeSlot tue = slot(DayOfWeek.TUE, "09:00", "11:00");
        assertFalse(mon.overlapsWith(tue));
    }

    @Test
    void overlapsWith_isSymmetric() {
        TimeSlot a = slot(DayOfWeek.FRI, "09:00", "11:00");
        TimeSlot b = slot(DayOfWeek.FRI, "10:00", "12:00");
        assertTrue(a.overlapsWith(b) == b.overlapsWith(a));

        TimeSlot c = slot(DayOfWeek.FRI, "13:00", "14:00");
        assertTrue(a.overlapsWith(c) == c.overlapsWith(a));
    }

    @Test
    void constructor_startEqualsEnd_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class,
                () -> slot(DayOfWeek.MON, "10:00", "10:00"));
    }

    @Test
    void constructor_startAfterEnd_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class,
                () -> slot(DayOfWeek.MON, "11:00", "09:00"));
    }

    @Test
    void equals_sameValues_areEqual() {
        TimeSlot a = slot(DayOfWeek.MON, "09:00", "10:00");
        TimeSlot b = slot(DayOfWeek.MON, "09:00", "10:00");
        assertEquals(a, b);
    }

    @Test
    void equals_anyFieldDiffers_areNotEqual() {
        TimeSlot base = slot(DayOfWeek.MON, "09:00", "10:00");
        assertNotEquals(base, slot(DayOfWeek.TUE, "09:00", "10:00"));
        assertNotEquals(base, slot(DayOfWeek.MON, "09:30", "10:00"));
        assertNotEquals(base, slot(DayOfWeek.MON, "09:00", "10:30"));
    }

    @Test
    void hashCode_equalSlots_haveSameHashCode() {
        TimeSlot a = slot(DayOfWeek.MON, "09:00", "10:00");
        TimeSlot b = slot(DayOfWeek.MON, "09:00", "10:00");
        assertEquals(a.hashCode(), b.hashCode());
    }

    // AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — tests for parse (to the end of the class)
    @Test
    void parse_readsWhatToStringWrites() {
        TimeSlot slot = new TimeSlot(DayOfWeek.WED, LocalTime.of(13, 0), LocalTime.of(14, 30));

        assertEquals(slot, TimeSlot.parse(slot.toString()));
        assertEquals(slot, TimeSlot.parse("  WED 13:00-14:30 "));
    }

    @Test
    void parse_badText_isRejected() {
        assertThrows(IllegalArgumentException.class, () -> TimeSlot.parse("WED 13:00"));
        assertThrows(IllegalArgumentException.class, () -> TimeSlot.parse("XYZ 13:00-14:00"));
        assertThrows(IllegalArgumentException.class, () -> TimeSlot.parse("WED 1pm-2pm"));
        assertThrows(IllegalArgumentException.class, () -> TimeSlot.parse("WED 07:00-09:00"));
        assertThrows(IllegalArgumentException.class, () -> TimeSlot.parse(null));
    }

    // A null day was accepted and would be saved as "null 09:00-10:00";
    // null times threw NullPointerException instead of IllegalArgumentException.
    @Test
    void timeSlotConstructor_nullArguments_throwIllegalArgument() {
        LocalTime nine = LocalTime.of(9, 0);
        LocalTime ten = LocalTime.of(10, 0);
        assertThrows(IllegalArgumentException.class, () -> new TimeSlot(null, nine, ten));
        assertThrows(IllegalArgumentException.class, () -> new TimeSlot(DayOfWeek.MON, null, ten));
        assertThrows(IllegalArgumentException.class, () -> new TimeSlot(DayOfWeek.MON, nine, null));
    }

    // AI: Claude Code (Opus 5.6) — reviewed by Berrak Başak, 22.12.2026 — Added the tests below
    @Test
    void parse_lowerCaseDayAndExtraSpaces_isAccepted_andBadDayIsExplained() {
        assertEquals(TimeSlot.parse("MON 09:00-11:00"), TimeSlot.parse("  mon   09:00-11:00 "));

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> TimeSlot.parse("SUN 09:00-11:00"));
        assertTrue(e.getMessage().contains("MON, TUE, WED, THU or FRI"), e.getMessage());
    }
}
