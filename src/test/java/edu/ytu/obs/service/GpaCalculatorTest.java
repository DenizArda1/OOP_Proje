package edu.ytu.obs.service;

import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.LetterGrade;
import edu.ytu.obs.model.Transcript;
import edu.ytu.obs.model.TranscriptEntry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 19.12.2026 — Added defect-driven test verifying TranscriptEntry immutability and null-element rejection after code review
class GpaCalculatorTest {

    private GpaCalculator gpaCalculator;
    private Transcript transcript;

    @BeforeEach
    void setUp() {
        gpaCalculator = new GpaCalculator();
        transcript = new Transcript();
    }

    @Test
    void calculateGpa_mixedTranscript_returnsExpectedWeightedGpa() {
        // Test inputs selected by Deniz Arda Şanal:
        // 3 cr BA (3.5) = 10.5
        // 4 cr AA (4.0) = 16.0
        // 2 cr CB (2.5) =  5.0
        // 3 cr BB (3.0) =  9.0
        // 4 cr BB (3.0) = 12.0
        // 1 cr AA (4.0) =  4.0
        // 4 cr CB (2.5) = 10.0
        // 2 cr CC (2.0) =  4.0
        // Total credits = 23, Total weighted points = 70.5 -> Expected GPA = 70.5 / 23.0 = 3.0652
        transcript.addCourseGrade(new Course("BLM1011", "Intro to CS", 3, 1), LetterGrade.BA);
        transcript.addCourseGrade(new Course("MAT1071", "Calculus I", 4, 1), LetterGrade.AA);
        transcript.addCourseGrade(new Course("TUR1001", "Turkish I", 2, 1), LetterGrade.CB);
        transcript.addCourseGrade(new Course("FIZ1001", "Physics I", 3, 1), LetterGrade.BB);
        transcript.addCourseGrade(new Course("BLM2012", "OOP", 4, 2), LetterGrade.BB);
        transcript.addCourseGrade(new Course("ISG1001", "Occupational Safety", 1, 1), LetterGrade.AA);
        transcript.addCourseGrade(new Course("BLM2021", "Data Structures", 4, 2), LetterGrade.CB);
        transcript.addCourseGrade(new Course("ATA1001", "History I", 2, 1), LetterGrade.CC);

        assertEquals(23, gpaCalculator.calculateTotalCredits(transcript));
        assertEquals(70.5 / 23.0, gpaCalculator.calculateGpa(transcript), 0.0001);
    }

    @Test
    void calculateGpa_emptyTranscript_returnsZero() {
        assertEquals(0, gpaCalculator.calculateTotalCredits(transcript));
        assertEquals(0.0, gpaCalculator.calculateGpa(transcript), 0.0001);
    }

    @Test
    void calculateGpa_repeatedCourse_usesOnlyLatestGrade() {
        // 3-credit course taken first with CC (2.0), then repeated with BA (3.5)
        // Expected total credits = 3 (counted once), Expected GPA = 3.5 (latest grade BA)
        Course algorithms = new Course("BLM3021", "Algorithm Analysis", 3, 3);
        transcript.addCourseGrade(algorithms, LetterGrade.CC);
        transcript.addCourseGrade(algorithms, LetterGrade.BA);

        assertEquals(3, gpaCalculator.calculateTotalCredits(transcript));
        assertEquals(3.5, gpaCalculator.calculateGpa(transcript), 0.0001);
    }

    @Test
    void transcript_nullEntryAndExternalListMutation_rejectedAndEncapsulated() {
        // Defect-driven test added after review: verifies TranscriptEntry rejects null and setEntries makes a validated copy
        Course math = new Course("MAT1071", "Calculus I", 4, 1);
        assertThrows(NullPointerException.class, () -> new TranscriptEntry(math, null));

        List<TranscriptEntry> externalList = new ArrayList<>();
        externalList.add(new TranscriptEntry(math, LetterGrade.CC));
        transcript.setEntries(externalList);

        // Mutating caller's external list must not alter internal transcript state
        externalList.add(new TranscriptEntry(math, LetterGrade.AA));
        assertEquals(2.0, gpaCalculator.calculateGpa(transcript), 0.0001);

        List<TranscriptEntry> listWithNull = new ArrayList<>();
        listWithNull.add(null);
        assertThrows(NullPointerException.class, () -> transcript.setEntries(listWithNull));
    }
}
