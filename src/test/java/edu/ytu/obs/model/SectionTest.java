package edu.ytu.obs.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

// AI: Claude Code (Sonnet 5.5, Opus 5.5) — reviewed by Berrak Başak, 19.12.2026 — time slot, quota and null checks; locking tests (getOccupancy, copy-on-write time slots, waiting for the section lock)
// AI: Claude Code (Sonnet 5.5) — reviewed by Berrak Başak, 22.12.2026 — null or blank section id test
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

    // AI: Claude Code (Sonnet 5.5) — reviewed by Berrak Başak, 19.12.2026 — Corrected after review: added this test
    @Test
    void setEnrolledCount_negativeThrows_zeroAndPositiveAccepted() {
        assertThrows(IllegalArgumentException.class, () -> section.setEnrolledCount(-1));
        assertDoesNotThrow(() -> section.setEnrolledCount(0));
        assertDoesNotThrow(() -> section.setEnrolledCount(25));
        assertEquals(25, section.getEnrolledCount());
    }

    // Waits until the thread is blocked on this section's lock, so the test does not depend on sleep timing.
    private void awaitQueuedOnSectionLock(Thread thread) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5_000;
        while (!section.getLock().hasQueuedThread(thread)) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError("thread never waited for the section lock");
            }
            Thread.sleep(5);
        }
    }

    @Test
    void getOccupancy_returnsEnrolledCountAndQuotaTogether() {
        section.setEnrolledCount(12);
        assertEquals(new Section.Occupancy(12, 30), section.getOccupancy());
    }

    @Test
    void addTimeSlot_listReturnedEarlierStaysUnchanged() {
        section.addTimeSlot(slot(DayOfWeek.MON, "09:00", "11:00"));
        List<TimeSlot> before = section.getTimeSlots();

        section.addTimeSlot(slot(DayOfWeek.TUE, "09:00", "11:00"));

        assertEquals(1, before.size());
        assertEquals(2, section.getTimeSlots().size());
    }

    @Test
    void setQuota_waitsWhileSectionLockIsHeld() throws InterruptedException {
        Thread writer = new Thread(() -> section.setQuota(40));
        section.getLock().lock();
        try {
            writer.start();
            awaitQueuedOnSectionLock(writer);
            assertEquals(30, section.getQuota());
        } finally {
            section.getLock().unlock();
        }
        writer.join(5_000);
        assertFalse(writer.isAlive());
        assertEquals(40, section.getQuota());
    }

    @Test
    void getOccupancy_waitsWhileSectionLockIsHeld() throws InterruptedException {
        AtomicReference<Section.Occupancy> result = new AtomicReference<>();
        Thread reader = new Thread(() -> result.set(section.getOccupancy()));
        section.getLock().lock();
        try {
            reader.start();
            awaitQueuedOnSectionLock(reader);
            assertNull(result.get());
            section.setEnrolledCount(25);
        } finally {
            section.getLock().unlock();
        }
        reader.join(5_000);
        assertFalse(reader.isAlive());
        assertEquals(new Section.Occupancy(25, 30), result.get());
    }

    @Test
    void constructor_nullCourseOrSemester_throws() {
        assertThrows(IllegalArgumentException.class,
                () -> new Section("S1", null, semester, "Dr. Yildiz", 30));
        assertThrows(IllegalArgumentException.class,
                () -> new Section("S1", course, null, "Dr. Yildiz", 30));
    }

    // The constructor accepted a null section id.
    @Test
    void sectionConstructor_nullOrBlankId_throws() {
        Course course = new Course("BLM2012", "OOP", 4, 2);
        Semester semester = new Semester("Fall", LocalDate.now(), LocalDate.now());
        assertThrows(IllegalArgumentException.class, () -> new Section(null, course, semester, "I", 10));
        assertThrows(IllegalArgumentException.class, () -> new Section("  ", course, semester, "I", 10));
    }

    // AI: Claude Code (Opus 5.6) — reviewed by Berrak Başak, 22.12.2026 — Added the tests below
    // Overlapping slots of one section were counted twice in the report.
    @Test
    void timeSlots_overlappingWithinOneSection_areRejectedAndOldOnesKept() {
        Section section = new Section("S1", new Course("C1", "Title", 3, 1), new Semester("Fall", null, null), null, 10);
        TimeSlot nineToEleven = TimeSlot.parse("MON 09:00-11:00");
        section.setTimeSlots(List.of(nineToEleven));

        assertThrows(IllegalArgumentException.class, () -> section.addTimeSlot(TimeSlot.parse("MON 10:00-12:00")));
        assertThrows(IllegalArgumentException.class, () -> section.setTimeSlots(
                List.of(TimeSlot.parse("TUE 09:00-11:00"), TimeSlot.parse("TUE 10:00-12:00"))));
        assertEquals(List.of(nineToEleven), section.getTimeSlots());

        section.addTimeSlot(TimeSlot.parse("MON 11:00-12:00")); // back to back is allowed
        assertEquals(2, section.getTimeSlots().size());
    }
}
