package edu.ytu.obs.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — Implemented active credit summation and completedCourses accessor per Section 1b
public class Student extends User {
    private int year;
    private Transcript transcript;
    private List<Enrollment> currentEnrollments;

    public Student(String studentId, String name, String surname, String password, int year) {
        super(studentId, name, surname, password);
        if (year < 1) {
            throw new IllegalArgumentException("Student year must be at least 1");
        }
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
        if (year < 1) {
            throw new IllegalArgumentException("Student year must be at least 1");
        }
        this.year = year;
    }

    public Transcript getTranscript() {
        return transcript;
    }

    public void setTranscript(Transcript transcript) {
        this.transcript = Objects.requireNonNull(transcript, "transcript cannot be null");
    }

    /**
     * Exposes completed/taken courses with their latest letter grades as required by Section 1b.
     */
    public Map<Course, LetterGrade> getCompletedCourses() {
        return transcript.getLatestGradesByCourse();
    }

    /**
     * Returns true if the student's latest grade in the given course is a passing grade.
     */
    public boolean hasPassedCourse(Course course) {
        LetterGrade latestGrade = transcript.getLatestGradesByCourse().get(course);
        return latestGrade != null && latestGrade.isPassing();
    }

    public List<Enrollment> getCurrentEnrollments() {
        return currentEnrollments;
    }

    public void setCurrentEnrollments(List<Enrollment> currentEnrollments) {
        this.currentEnrollments = Objects.requireNonNull(currentEnrollments, "currentEnrollments cannot be null");
    }

    /**
     * Sums credits of all currently ACTIVE enrollments.
     */
    public int getCurrentTotalCredits() {
        int total = 0;
        for (Enrollment enrollment : currentEnrollments) {
            if (enrollment != null
                    && enrollment.getStatus() == EnrollmentStatus.ACTIVE
                    && enrollment.getSection() != null
                    && enrollment.getSection().getCourse() != null) {
                total += enrollment.getSection().getCourse().getCredits();
            }
        }
        return total;
    }
}
