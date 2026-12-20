package edu.ytu.obs.model;

import edu.ytu.obs.service.GpaCalculator;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 20.12.2026 — Backed Transcript entries with volatile CopyOnWriteArrayList for thread-safe snapshot reads during auto-save/reporting
public class Transcript {
    private static final GpaCalculator GPA_CALCULATOR = new GpaCalculator();

    private volatile CopyOnWriteArrayList<TranscriptEntry> entries;

    public Transcript() {
        this.entries = new CopyOnWriteArrayList<>();
    }

    public List<TranscriptEntry> getEntries() {
        return Collections.unmodifiableList(entries);
    }

    public void setEntries(List<TranscriptEntry> entries) {
        Objects.requireNonNull(entries, "entries cannot be null");
        for (TranscriptEntry entry : entries) {
            Objects.requireNonNull(entry, "entries must not contain null elements");
        }
        this.entries = new CopyOnWriteArrayList<>(entries);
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
