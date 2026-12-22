package edu.ytu.obs.service;

import edu.ytu.obs.exception.EnrollmentException;
import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.Enrollment;
import edu.ytu.obs.model.EnrollmentStatus;
import edu.ytu.obs.model.LetterGrade;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.Student;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 19.12.2026 — Added defect-driven test blocking Student year > 4 after code review of Student & YearRule
class PrerequisiteCheckerTest {

    private PrerequisiteChecker prerequisiteChecker;
    private Semester openSemester;

    private Course introCourse;
    private Course advancedCourse;

    @BeforeEach
    void setUp() {
        prerequisiteChecker = new PrerequisiteChecker();
        openSemester = new Semester(
                "2026-2027 Fall",
                LocalDate.now().minusDays(5),
                LocalDate.now().plusDays(5)
        );

        introCourse = new Course("BLM1011", "Intro to CS", 4, 1);
        advancedCourse = new Course("BLM2012", "Object Oriented Programming", 4, 2);
        advancedCourse.addPrerequisite(introCourse);
    }

    @Test
    void checkEligibility_studentWithDcPrerequisite_succeeds() {
        // 1) Student passed prerequisite with boundary passing grade DC (1.5)
        Student student = new Student("22011001", "Deniz", "Sanal", "1234", 2);
        student.getTranscript().addCourseGrade(introCourse, LetterGrade.DC);
        Section targetSection = new Section("BLM2012-1", advancedCourse, openSemester, "Dr. Yildiz", 40);

        assertDoesNotThrow(() -> prerequisiteChecker.checkEligibility(student, targetSection));
    }

    @Test
    void checkEligibility_studentWithFfInPrerequisite_throwsException() {
        // 2) Student failed prerequisite with FF (0.0)
        Student student = new Student("22011002", "Ali", "Kaya", "1234", 2);
        student.getTranscript().addCourseGrade(introCourse, LetterGrade.FF);
        Section targetSection = new Section("BLM2012-1", advancedCourse, openSemester, "Dr. Yildiz", 40);

        assertThrows(EnrollmentException.class,
                () -> prerequisiteChecker.checkEligibility(student, targetSection));
    }

    @Test
    void checkEligibility_studentWith26CreditsAdding3Credits_throwsException() {
        // 3) Student currently has 26 active credits (limit is 28) and tries to add a 3-credit course (29 > 28)
        Student student = new Student("22011003", "Ayse", "Demir", "1234", 2);
        enrollActively(student, new Course("C1", "Course 1", 4, 1), "S1");
        enrollActively(student, new Course("C2", "Course 2", 4, 1), "S2");
        enrollActively(student, new Course("C3", "Course 3", 4, 1), "S3");
        enrollActively(student, new Course("C4", "Course 4", 4, 1), "S4");
        enrollActively(student, new Course("C5", "Course 5", 4, 2), "S5");
        enrollActively(student, new Course("C6", "Course 6", 3, 2), "S6");
        enrollActively(student, new Course("C7", "Course 7", 3, 2), "S7");
        assertEquals(26, student.getCurrentTotalCredits());

        Course extraThreeCreditCourse = new Course("BLM2099", "Technical Elective", 3, 2);
        Section extraSection = new Section("BLM2099-1", extraThreeCreditCourse, openSemester, "Dr. Demir", 30);

        assertThrows(EnrollmentException.class,
                () -> prerequisiteChecker.checkEligibility(student, extraSection));
    }

    @Test
    void checkEligibility_studentRepeatingDdFailedCourse_succeeds() {
        // 4) Student previously failed introCourse with DD (1.0 < DC 1.5) and re-enrolls to repeat it
        Student student = new Student("22011004", "Mehmet", "Oz", "1234", 1);
        student.getTranscript().addCourseGrade(introCourse, LetterGrade.DD);
        Section repeatSection = new Section("BLM1011-1", introCourse, openSemester, "Dr. Arslan", 50);

        assertDoesNotThrow(() -> prerequisiteChecker.checkEligibility(student, repeatSection));
    }

    @Test
    void checkEligibility_secondYearStudentWith356GpaTakingThirdYearCourse_succeeds() {
        // 5) 2nd-year student with exact 3.56 GPA (89.0 points / 25 credits: 14 cr AA + 11 cr BB)
        // attempts an upper-year (3rd-year) course without unmet prerequisites -> allowed (GPA >= 3.00 -> year + 1)
        Student student = new Student("22011005", "Zeynep", "Celik", "1234", 2);
        student.getTranscript().addCourseGrade(new Course("M1", "Math 1", 4, 1), LetterGrade.AA);
        student.getTranscript().addCourseGrade(new Course("M2", "Math 2", 4, 1), LetterGrade.AA);
        student.getTranscript().addCourseGrade(new Course("P1", "Prog 1", 3, 1), LetterGrade.AA);
        student.getTranscript().addCourseGrade(new Course("P2", "Prog 2", 3, 1), LetterGrade.AA);
        student.getTranscript().addCourseGrade(new Course("D1", "Logic", 4, 2), LetterGrade.BB);
        student.getTranscript().addCourseGrade(new Course("D2", "Circuits", 4, 2), LetterGrade.BB);
        student.getTranscript().addCourseGrade(new Course("D3", "Discrete", 3, 2), LetterGrade.BB);
        assertEquals(3.56, student.getTranscript().computeGpa(), 0.0001);

        Course upperYearCourse = new Course("BLM3011", "Operating Systems", 4, 3);
        Section upperYearSection = new Section("BLM3011-1", upperYearCourse, openSemester, "Dr. Korkmaz", 45);

        assertDoesNotThrow(() -> prerequisiteChecker.checkEligibility(student, upperYearSection));
    }

    @Test
    void studentYear_aboveMaxUndergraduateYear_throwsIllegalArgumentException() {
        // Defect-driven test added after review: AI initially omitted upper year bound (> 4), allowing YearRule bypass
        assertThrows(IllegalArgumentException.class,
                () -> new Student("22011999", "Invalid", "Year", "1234", 5));

        Student validStudent = new Student("22011006", "Valid", "Student", "1234", 4);
        assertThrows(IllegalArgumentException.class, () -> validStudent.setYear(99));
        assertThrows(IllegalArgumentException.class,
                () -> new Student("   ", "Blank", "Id", "1234", 1));
    }

    @Test
    void checkEligibility_activeEnrollmentsInPastSemester_doNotBlockNewSemester() {
        // Active 28 credits and same course in a previous semester must not block enrollment in a new open semester
        Semester pastSemester = new Semester(
                "2025-2026 Spring",
                LocalDate.now().minusMonths(6),
                LocalDate.now().minusMonths(5)
        );
        Student student = new Student("22011007", "Ece", "Yildiz", "1234", 2);

        // Fill 28 active credits in pastSemester, including introCourse
        Section pastIntro = new Section("BLM1011-OLD", introCourse, pastSemester, "Dr. Old", 40);
        student.getCurrentEnrollments().add(new Enrollment(
                "ENR-OLD-1", student, pastIntro, LocalDateTime.now().minusMonths(6), EnrollmentStatus.ACTIVE));
        for (int i = 1; i <= 6; i++) {
            Course pastCourse = new Course("OLD" + i, "Old Course " + i, 4, 1);
            Section pastSec = new Section("OLD-SEC-" + i, pastCourse, pastSemester, "Dr. Old", 40);
            student.getCurrentEnrollments().add(new Enrollment(
                    "ENR-OLD-C" + i, student, pastSec, LocalDateTime.now().minusMonths(6), EnrollmentStatus.ACTIVE));
        }
        assertEquals(28, student.getCurrentTotalCredits(pastSemester));
        assertEquals(0, student.getCurrentTotalCredits(openSemester));

        // Enrolling into introCourse in the new openSemester succeeds
        Section currentIntro = new Section("BLM1011-NEW", introCourse, openSemester, "Dr. New", 40);
        assertDoesNotThrow(() -> prerequisiteChecker.checkEligibility(student, currentIntro));

        // Duplicate ACTIVE enrollment within the SAME openSemester is still blocked
        student.getCurrentEnrollments().add(new Enrollment(
                "ENR-NEW-1", student, currentIntro, LocalDateTime.now(), EnrollmentStatus.ACTIVE));
        Section anotherSectionSameCourse = new Section("BLM1011-NEW2", introCourse, openSemester, "Dr. New2", 40);
        assertThrows(EnrollmentException.class,
                () -> prerequisiteChecker.checkEligibility(student, anotherSectionSameCourse));
    }

    private void enrollActively(Student student, Course course, String sectionId) {
        Section section = new Section(sectionId, course, openSemester, "Instructor", 50);
        Enrollment enrollment = new Enrollment(
                "ENR-" + sectionId,
                student,
                section,
                LocalDateTime.now(),
                EnrollmentStatus.ACTIVE
        );
        student.getCurrentEnrollments().add(enrollment);
    }
}
