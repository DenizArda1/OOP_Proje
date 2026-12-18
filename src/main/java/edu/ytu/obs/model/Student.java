package edu.ytu.obs.model;

import java.util.ArrayList;
import java.util.List;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML stub & boilerplate generated
public class Student extends User {
    private int year;
    private Transcript transcript;
    private List<Enrollment> currentEnrollments;

    public Student(String studentId, String name, String surname, String password, int year) {
        super(studentId, name, surname, password);
        this.year = year;
        this.transcript = new Transcript();
        this.currentEnrollments = new ArrayList<>();
    }

    public String getStudentId() {
        return id;
    }

    public int getYear() {
        return year;
    }

    public void setYear(int year) {
        this.year = year;
    }

    public Transcript getTranscript() {
        return transcript;
    }

    public void setTranscript(Transcript transcript) {
        this.transcript = transcript;
    }

    public List<Enrollment> getCurrentEnrollments() {
        return currentEnrollments;
    }

    public void setCurrentEnrollments(List<Enrollment> currentEnrollments) {
        this.currentEnrollments = currentEnrollments;
    }

    public int getCurrentTotalCredits() {
        throw new UnsupportedOperationException("TODO (Kisi 1): Compute active enrollment credits");
    }
}
