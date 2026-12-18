package edu.ytu.obs.model;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML stub & boilerplate generated
public class TranscriptEntry {
    private Course course;
    private LetterGrade grade;

    public TranscriptEntry(Course course, LetterGrade grade) {
        this.course = course;
        this.grade = grade;
    }

    public Course getCourse() {
        return course;
    }

    public void setCourse(Course course) {
        this.course = course;
    }

    public LetterGrade getGrade() {
        return grade;
    }

    public void setGrade(LetterGrade grade) {
        this.grade = grade;
    }
}
