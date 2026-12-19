package edu.ytu.obs.service;

import edu.ytu.obs.model.Classroom;
import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.DayOfWeek;
import edu.ytu.obs.model.Enrollment;
import edu.ytu.obs.model.EnrollmentStatus;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.Student;
import edu.ytu.obs.model.TimeSlot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// AI: Claude Code (Sonnet 5.5) — reviewed by Berrak Başak, 19.12.2026 — Wrote tests for student and classroom conflicts using the cases selected by Berrak Başak
class TimetableConflictCheckerTest {

    private TimetableConflictChecker checker;
    private Semester fall;
    private Semester spring;
    private Student student;
    private int enrollmentCounter;

    @BeforeEach
    void setUp() {
        checker = new TimetableConflictChecker();
        fall = new Semester("2026-2027 Fall", LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30));
        spring = new Semester("2026-2027 Spring", LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 28));
        student = new Student("S1", "Ada", "Yilmaz", "pw", 2);
        enrollmentCounter = 0;
    }

    // ---------- helpers ----------

    private static TimeSlot slot(DayOfWeek day, String start, String end) {
        return new TimeSlot(day, LocalTime.parse(start), LocalTime.parse(end));
    }

    private Section section(String id, Semester semester, TimeSlot... slots) {
        Course course = new Course("C-" + id, "Course " + id, 3, 1);
        Section section = new Section(id, course, semester, "Instructor", 50);
        for (TimeSlot slot : slots) {
            section.addTimeSlot(slot);
        }
        return section;
    }

    private Section sectionInRoom(String id, Semester semester, Classroom room, TimeSlot... slots) {
        Section section = section(id, semester, slots);
        section.setClassroom(room);
        return section;
    }

    private void enroll(Section section, EnrollmentStatus status) {
        enrollmentCounter++;
        student.getCurrentEnrollments().add(new Enrollment(
                "ENR-" + enrollmentCounter, student, section, LocalDateTime.now(), status));
    }

    // ---------- student conflicts ----------

    @Test
    void findStudentConflicts_oneHourOverlap_returnsExistingSection() {
        Section existing = section("A-1", fall, slot(DayOfWeek.MON, "09:00", "11:00"));
        enroll(existing, EnrollmentStatus.ACTIVE);
        Section candidate = section("B-1", fall, slot(DayOfWeek.MON, "10:00", "12:00"));

        assertEquals(List.of(existing), checker.findStudentConflicts(student, candidate));
    }

    @Test
    void findStudentConflicts_backToBack_returnsEmptyList() {
        enroll(section("A-1", fall, slot(DayOfWeek.MON, "09:00", "10:00")), EnrollmentStatus.ACTIVE);
        Section candidate = section("B-1", fall, slot(DayOfWeek.MON, "10:00", "11:00"));

        assertTrue(checker.findStudentConflicts(student, candidate).isEmpty());
    }

    @Test
    void findStudentConflicts_differentDay_returnsEmptyList() {
        enroll(section("A-1", fall, slot(DayOfWeek.MON, "09:00", "11:00")), EnrollmentStatus.ACTIVE);
        Section candidate = section("B-1", fall, slot(DayOfWeek.TUE, "09:00", "11:00"));

        assertTrue(checker.findStudentConflicts(student, candidate).isEmpty());
    }

    @Test
    void findStudentConflicts_overlapsTwoSections_returnsBoth() {
        Section first = section("A-1", fall, slot(DayOfWeek.MON, "09:00", "10:00"));
        Section second = section("A-2", fall, slot(DayOfWeek.WED, "13:00", "14:00"));
        enroll(first, EnrollmentStatus.ACTIVE);
        enroll(second, EnrollmentStatus.ACTIVE);
        Section candidate = section("B-1", fall,
                slot(DayOfWeek.MON, "09:30", "10:30"),
                slot(DayOfWeek.WED, "13:30", "14:30"));

        assertEquals(List.of(first, second), checker.findStudentConflicts(student, candidate));
    }

    @Test
    void findStudentConflicts_sameSectionOverlapsInTwoSlots_isReturnedOnce() {
        Section existing = section("A-1", fall,
                slot(DayOfWeek.MON, "09:00", "10:00"),
                slot(DayOfWeek.WED, "09:00", "10:00"));
        enroll(existing, EnrollmentStatus.ACTIVE);
        Section candidate = section("B-1", fall,
                slot(DayOfWeek.MON, "09:30", "10:30"),
                slot(DayOfWeek.WED, "09:30", "10:30"));

        assertEquals(List.of(existing), checker.findStudentConflicts(student, candidate));
    }

    @Test
    void findStudentConflicts_droppedEnrollment_isIgnored() {
        enroll(section("A-1", fall, slot(DayOfWeek.MON, "09:00", "11:00")), EnrollmentStatus.DROPPED);
        Section candidate = section("B-1", fall, slot(DayOfWeek.MON, "10:00", "12:00"));

        assertTrue(checker.findStudentConflicts(student, candidate).isEmpty());
    }

    @Test
    void findStudentConflicts_waitlistedEnrollment_isIgnored() {
        enroll(section("A-1", fall, slot(DayOfWeek.MON, "09:00", "11:00")), EnrollmentStatus.WAITLISTED);
        Section candidate = section("B-1", fall, slot(DayOfWeek.MON, "10:00", "12:00"));

        assertTrue(checker.findStudentConflicts(student, candidate).isEmpty());
    }

    @Test
    void findStudentConflicts_differentSemester_isIgnored() {
        enroll(section("A-1", spring, slot(DayOfWeek.MON, "09:00", "11:00")), EnrollmentStatus.ACTIVE);
        Section candidate = section("B-1", fall, slot(DayOfWeek.MON, "10:00", "12:00"));

        assertTrue(checker.findStudentConflicts(student, candidate).isEmpty());
    }

    @Test
    void findStudentConflicts_noEnrollments_returnsEmptyListNotNull() {
        Section candidate = section("B-1", fall, slot(DayOfWeek.MON, "10:00", "12:00"));

        List<Section> result = checker.findStudentConflicts(student, candidate);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void findStudentConflicts_nullArguments_throwIllegalArgumentException() {
        Section candidate = section("B-1", fall, slot(DayOfWeek.MON, "10:00", "12:00"));

        assertThrows(IllegalArgumentException.class, () -> checker.findStudentConflicts(null, candidate));
        assertThrows(IllegalArgumentException.class, () -> checker.findStudentConflicts(student, null));
    }

    // ---------- classroom conflicts ----------

    @Test
    void findClassroomConflicts_doubleBooking_returnsOtherSection() {
        Classroom room = new Classroom("Z-01", 60, "Main");
        Section existing = sectionInRoom("A-1", fall, room, slot(DayOfWeek.MON, "09:00", "11:00"));
        Section candidate = sectionInRoom("B-1", fall, room, slot(DayOfWeek.MON, "10:00", "12:00"));

        assertEquals(List.of(existing), checker.findClassroomConflicts(candidate, List.of(existing)));
    }

    @Test
    void findClassroomConflicts_backToBackInSameRoom_returnsEmptyList() {
        Classroom room = new Classroom("Z-01", 60, "Main");
        Section existing = sectionInRoom("A-1", fall, room, slot(DayOfWeek.MON, "09:00", "10:00"));
        Section candidate = sectionInRoom("B-1", fall, room, slot(DayOfWeek.MON, "10:00", "11:00"));

        assertTrue(checker.findClassroomConflicts(candidate, List.of(existing)).isEmpty());
    }

    @Test
    void findClassroomConflicts_differentRoomSameTime_returnsEmptyList() {
        Section existing = sectionInRoom("A-1", fall, new Classroom("Z-01", 60, "Main"),
                slot(DayOfWeek.MON, "09:00", "11:00"));
        Section candidate = sectionInRoom("B-1", fall, new Classroom("Z-02", 60, "Main"),
                slot(DayOfWeek.MON, "09:00", "11:00"));

        assertTrue(checker.findClassroomConflicts(candidate, List.of(existing)).isEmpty());
    }

    @Test
    void findClassroomConflicts_differentSemesterSameRoom_returnsEmptyList() {
        Classroom room = new Classroom("Z-01", 60, "Main");
        Section existing = sectionInRoom("A-1", spring, room, slot(DayOfWeek.MON, "09:00", "11:00"));
        Section candidate = sectionInRoom("B-1", fall, room, slot(DayOfWeek.MON, "09:00", "11:00"));

        assertTrue(checker.findClassroomConflicts(candidate, List.of(existing)).isEmpty());
    }

    @Test
    void findClassroomConflicts_candidateInList_isNotComparedWithItself() {
        Classroom room = new Classroom("Z-01", 60, "Main");
        Section candidate = sectionInRoom("B-1", fall, room, slot(DayOfWeek.MON, "09:00", "11:00"));

        assertTrue(checker.findClassroomConflicts(candidate, List.of(candidate)).isEmpty());
    }

    @Test
    void findClassroomConflicts_overlapsInTwoSlots_isReturnedOnce() {
        Classroom room = new Classroom("Z-01", 60, "Main");
        Section existing = sectionInRoom("A-1", fall, room,
                slot(DayOfWeek.MON, "09:00", "10:00"),
                slot(DayOfWeek.WED, "09:00", "10:00"));
        Section candidate = sectionInRoom("B-1", fall, room,
                slot(DayOfWeek.MON, "09:30", "10:30"),
                slot(DayOfWeek.WED, "09:30", "10:30"));

        assertEquals(List.of(existing), checker.findClassroomConflicts(candidate, List.of(existing)));
    }

    @Test
    void findClassroomConflicts_emptyList_returnsEmptyListNotNull() {
        Classroom room = new Classroom("Z-01", 60, "Main");
        Section candidate = sectionInRoom("B-1", fall, room, slot(DayOfWeek.MON, "09:00", "11:00"));

        List<Section> result = checker.findClassroomConflicts(candidate, new ArrayList<>());

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void findClassroomConflicts_candidateWithoutClassroom_throwsIllegalArgumentException() {
        Section candidate = section("B-1", fall, slot(DayOfWeek.MON, "09:00", "11:00"));

        assertThrows(IllegalArgumentException.class,
                () -> checker.findClassroomConflicts(candidate, new ArrayList<>()));
    }

    @Test
    void findClassroomConflicts_otherSectionWithoutClassroom_throwsIllegalArgumentException() {
        Classroom room = new Classroom("Z-01", 60, "Main");
        Section noRoom = section("A-1", fall, slot(DayOfWeek.MON, "09:00", "11:00"));
        Section candidate = sectionInRoom("B-1", fall, room, slot(DayOfWeek.MON, "09:00", "11:00"));

        assertThrows(IllegalArgumentException.class,
                () -> checker.findClassroomConflicts(candidate, List.of(noRoom)));
    }

    @Test
    void findClassroomConflicts_nullArguments_throwIllegalArgumentException() {
        Classroom room = new Classroom("Z-01", 60, "Main");
        Section candidate = sectionInRoom("B-1", fall, room, slot(DayOfWeek.MON, "09:00", "11:00"));

        assertThrows(IllegalArgumentException.class,
                () -> checker.findClassroomConflicts(null, new ArrayList<>()));
        assertThrows(IllegalArgumentException.class,
                () -> checker.findClassroomConflicts(candidate, null));
    }
}
