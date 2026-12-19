package edu.ytu.obs.model;

import java.util.Objects;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 19.12.2026 — Corrected after review: made TranscriptEntry immutable (final fields, removed setters) and added non-null checks to protect transcript grade history from external tampering
public class TranscriptEntry {
    private final Course course;
    private final LetterGrade grade;

    public TranscriptEntry(Course course, LetterGrade grade) {
        this.course = Objects.requireNonNull(course, "course cannot be null");
        this.grade = Objects.requireNonNull(grade, "grade cannot be null");
    }

    public Course getCourse() {
        return course;
    }

    public LetterGrade getGrade() {
        return grade;
    }
}
