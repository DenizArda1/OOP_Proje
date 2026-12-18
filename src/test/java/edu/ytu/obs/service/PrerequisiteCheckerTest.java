package edu.ytu.obs.service;

import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — JUnit 5 test skeleton drafted per Section 0 & Section 2b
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
    @Disabled("TODO (Deniz): Choose student WITH prerequisite scenario")
    void checkEligibility_studentWithPrerequisite_succeeds() {
        Section targetSection = new Section("BLM2012-1", advancedCourse, openSemester, "Dr. Yildiz", 40);
        // Arrange, Act & Assert
    }

    @Test
    @Disabled("TODO (Deniz): Choose student WITHOUT prerequisite scenario")
    void checkEligibility_studentWithoutPrerequisite_throwsException() {
        Section targetSection = new Section("BLM2012-1", advancedCourse, openSemester, "Dr. Yildiz", 40);
        // Arrange, Act & Assert
    }

    @Test
    @Disabled("TODO (Deniz): Choose student OVER 28-credit limit scenario")
    void checkEligibility_studentOverCreditLimit_throwsException() {
        // Arrange, Act & Assert
    }

    @Test
    @Disabled("TODO (Deniz): Choose student REPEATING a failed course scenario")
    void checkEligibility_studentRepeatingFailedCourse_succeeds() {
        // Arrange, Act & Assert
    }

    @Test
    @Disabled("TODO (Deniz): Optional YearRule upper-year GPA >= 3.00 vs < 3.00 scenario")
    void checkEligibility_yearRuleWithGpaThreshold_enforcesUpperYearRule() {
        // Arrange, Act & Assert
    }
}
