package edu.ytu.obs.model;

import java.util.ArrayList;
import java.util.List;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML stub & boilerplate generated
public class Transcript {
    private List<TranscriptEntry> entries;

    public Transcript() {
        this.entries = new ArrayList<>();
    }

    public List<TranscriptEntry> getEntries() {
        return entries;
    }

    public void setEntries(List<TranscriptEntry> entries) {
        this.entries = entries;
    }

    public void addCourseGrade(Course course, LetterGrade grade) {
        throw new UnsupportedOperationException("TODO (Kisi 1): Add entry to transcript");
    }
}
