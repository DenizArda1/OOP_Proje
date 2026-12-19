package edu.ytu.obs.service;

import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.LetterGrade;
import edu.ytu.obs.model.Transcript;

import java.util.Map;
import java.util.Objects;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 19.12.2026 — No corrections after review; verified latest-grade resolution on repeats and zero-credit / empty-transcript division safety
public class GpaCalculator {

    /**
     * Computes weighted GPA across distinct courses in the transcript, using only the latest grade for repeated courses.
     * Returns 0.0 for an empty transcript.
     */
    public double calculateGpa(Transcript transcript) {
        Objects.requireNonNull(transcript, "transcript cannot be null");
        Map<Course, LetterGrade> latestGrades = transcript.getLatestGradesByCourse();
        if (latestGrades.isEmpty()) {
            return 0.0;
        }

        double totalWeightedPoints = 0.0;
        int totalCredits = 0;

        for (Map.Entry<Course, LetterGrade> entry : latestGrades.entrySet()) {
            Course course = entry.getKey();
            LetterGrade grade = entry.getValue();
            int credits = course.getCredits();
            totalWeightedPoints += credits * grade.getCoefficient();
            totalCredits += credits;
        }

        return totalCredits == 0 ? 0.0 : totalWeightedPoints / totalCredits;
    }

    /**
     * Computes total credits of all distinct courses in the transcript (counting repeated courses once, including FF).
     */
    public int calculateTotalCredits(Transcript transcript) {
        Objects.requireNonNull(transcript, "transcript cannot be null");
        int totalCredits = 0;
        for (Course course : transcript.getLatestGradesByCourse().keySet()) {
            totalCredits += course.getCredits();
        }
        return totalCredits;
    }
}
