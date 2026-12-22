package edu.ytu.obs.gui;

import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.LetterGrade;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.Student;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 22.12.2026 — Unit tests for Scenario 1 simulation batch (synchronized vs unsynchronized), Turkish Keys.fold search filter, and Student.getCompletedCourses
class SimulationViewTest {

    @Test
    void runSimulationBatch_synchronizedMode_maintainsQuotaAndCountConsistency() {
        SimulationView.SimulationResult result = SimulationView.runSimulationBatch(true, null);

        assertFalse(result.inconsistencyDetected(),
                "Synchronized Scenario 1 simulation must never produce over-enrollment or lost updates");
        for (int i = 0; i < result.sections().size(); i++) {
            Section sec = result.sections().get(i);
            assertTrue(sec.getEnrolledCount() <= sec.getQuota(),
                    "Section " + sec.getSectionId() + " exceeded quota in synchronized mode");
            assertEquals(result.actualCounts()[i], sec.getEnrolledCount(),
                    "Section " + sec.getSectionId() + " enrolledCount mismatched actual active records");
        }
    }

    @Test
    void runSimulationBatch_unsynchronizedMode_producesObservableRaceInconsistency() {
        boolean inconsistencyObserved = false;
        for (int attempt = 0; attempt < 5 && !inconsistencyObserved; attempt++) {
            SimulationView.SimulationResult result = SimulationView.runSimulationBatch(false, null);
            if (result.inconsistencyDetected()) {
                inconsistencyObserved = true;
            }
        }
        assertTrue(inconsistencyObserved,
                "Unsynchronized Scenario 1 simulation must produce over-enrollment or lost updates");
    }

    @Test
    void matchesSectionFilter_turkishDotlessAndCapitalI_matchesCorrectlyViaKeysFold() {
        Semester fall = new Semester("2026-2027 Fall", LocalDate.now().minusDays(2), LocalDate.now().plusDays(5));
        Course course = new Course("BLM2012", "Object Oriented Programming", 4, 2);
        Section section = new Section("BLM2012-01", course, fall, "Dr. Işık Kaya", 40);

        assertTrue(CourseSearchView.matchesSectionFilter(section, fall, "", "ışık", "All Days"),
                "Lowercase Turkish 'ışık' must match instructor 'Dr. Işık Kaya'");
    }

    @Test
    void getCompletedCourses_excludesFailedCoursesAndReturnsOnlyPassedCourses() {
        Course passedDc = new Course("BLM1011", "Intro to CS", 4, 1);
        Course failedDd = new Course("MAT1071", "Mathematics 1", 4, 1);
        Course failedFf = new Course("BLM2611", "Logic Circuits", 4, 2);

        Student student = new Student("22011001", "Deniz", "Sanal", "hash", 2);
        student.getTranscript().addCourseGrade(passedDc, LetterGrade.DC);
        student.getTranscript().addCourseGrade(failedDd, LetterGrade.DD);
        student.getTranscript().addCourseGrade(failedFf, LetterGrade.FF);

        assertEquals(1, student.getCompletedCourses().size());
        assertEquals(LetterGrade.DC, student.getCompletedCourses().get(passedDc));
        assertFalse(student.getCompletedCourses().containsKey(failedDd));
        assertFalse(student.getCompletedCourses().containsKey(failedFf));
    }
}
