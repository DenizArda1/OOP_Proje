package edu.ytu.obs.model;

import edu.ytu.obs.service.GpaCalculator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — Implemented grade history list, latest-grade resolution, and GPA/credit delegation
public class Transcript {
    private List<TranscriptEntry> entries;

    public Transcript() {
        this.entries = new ArrayList<>();
    }

    public List<TranscriptEntry> getEntries() {
        return Collections.unmodifiableList(entries);
    }

    public void setEntries(List<TranscriptEntry> entries) {
        this.entries = new ArrayList<>(Objects.requireNonNull(entries, "entries cannot be null"));
    }

    public void addCourseGrade(Course course, LetterGrade grade) {
        Objects.requireNonNull(course, "course cannot be null");
        Objects.requireNonNull(grade, "grade cannot be null");
        this.entries.add(new TranscriptEntry(course, grade));
    }

    /**
     * Resolves each distinct course in the transcript to its most recently recorded grade.
     */
    public Map<Course, LetterGrade> getLatestGradesByCourse() {
        Map<Course, LetterGrade> latestGrades = new LinkedHashMap<>();
        for (TranscriptEntry entry : entries) {
            if (entry != null && entry.getCourse() != null && entry.getGrade() != null) {
                latestGrades.put(entry.getCourse(), entry.getGrade());
            }
        }
        return Collections.unmodifiableMap(latestGrades);
    }

    /**
     * Computes GPA as specified in Section 1b of the project document by delegating to GpaCalculator.
     */
    public double computeGpa() {
        return new GpaCalculator().calculateGpa(this);
    }

    /**
     * Computes total unique attempted credits as specified in Section 1b by delegating to GpaCalculator.
     */
    public int computeTotalCredits() {
        return new GpaCalculator().calculateTotalCredits(this);
    }
}
