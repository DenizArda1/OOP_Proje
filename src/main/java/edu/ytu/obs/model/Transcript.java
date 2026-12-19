package edu.ytu.obs.model;

import edu.ytu.obs.service.GpaCalculator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 19.12.2026 — Corrected after review: replaced per-call GpaCalculator allocation with shared static final instance and added null-element rejection in setEntries()
public class Transcript {
    private static final GpaCalculator GPA_CALCULATOR = new GpaCalculator();

    private List<TranscriptEntry> entries;

    public Transcript() {
        this.entries = new ArrayList<>();
    }

    public List<TranscriptEntry> getEntries() {
        return Collections.unmodifiableList(entries);
    }

    public void setEntries(List<TranscriptEntry> entries) {
        Objects.requireNonNull(entries, "entries cannot be null");
        List<TranscriptEntry> copy = new ArrayList<>(entries.size());
        for (TranscriptEntry entry : entries) {
            Objects.requireNonNull(entry, "entries must not contain null elements");
            copy.add(entry);
        }
        this.entries = copy;
    }

    public void addCourseGrade(Course course, LetterGrade grade) {
        this.entries.add(new TranscriptEntry(course, grade));
    }

    /**
     * Resolves each distinct course in the transcript to its most recently recorded grade.
     */
    public Map<Course, LetterGrade> getLatestGradesByCourse() {
        Map<Course, LetterGrade> latestGrades = new LinkedHashMap<>();
        for (TranscriptEntry entry : entries) {
            latestGrades.put(entry.getCourse(), entry.getGrade());
        }
        return Collections.unmodifiableMap(latestGrades);
    }

    /**
     * Computes GPA as specified in Section 1b of the project document by delegating to shared GpaCalculator.
     */
    public double computeGpa() {
        return GPA_CALCULATOR.calculateGpa(this);
    }

    /**
     * Computes total unique attempted credits as specified in Section 1b by delegating to shared GpaCalculator.
     */
    public int computeTotalCredits() {
        return GPA_CALCULATOR.calculateTotalCredits(this);
    }
}
