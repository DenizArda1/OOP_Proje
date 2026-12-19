package edu.ytu.obs.model;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 19.12.2026 — Corrected after review: enforced undergraduate year upper bound (1..4) and backed currentEnrollments with thread-safe CopyOnWriteArrayList defensive copy
public class Student extends User {
    public static final int MIN_YEAR = 1;
    public static final int MAX_YEAR = 4;

    private int year;
    private Transcript transcript;
    private List<Enrollment> currentEnrollments;

    public Student(String studentId, String name, String surname, String password, int year) {
        super(studentId, name, surname, password);
        validateYear(year);
        this.year = year;
        this.transcript = new Transcript();
        this.currentEnrollments = new CopyOnWriteArrayList<>();
    }

    private static void validateYear(int year) {
        if (year < MIN_YEAR || year > MAX_YEAR) {
            throw new IllegalArgumentException(
                    "Student year must be between " + MIN_YEAR + " and " + MAX_YEAR + ": " + year);
        }
    }

    public String getStudentId() {
        return id;
    }

    public int getYear() {
        return year;
    }

    public void setYear(int year) {
        validateYear(year);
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
        Objects.requireNonNull(currentEnrollments, "currentEnrollments cannot be null");
        for (Enrollment enrollment : currentEnrollments) {
            Objects.requireNonNull(enrollment, "currentEnrollments must not contain null elements");
        }
        this.currentEnrollments = new CopyOnWriteArrayList<>(currentEnrollments);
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
