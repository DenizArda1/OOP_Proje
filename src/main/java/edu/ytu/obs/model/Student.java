package edu.ytu.obs.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 22.12.2026 — Corrected after review: filtered getCompletedCourses() to passing grades only (>= DC), added semester-scoped getCurrentTotalCredits(Semester), non-blank studentId validation, and year bound (1..4)
public class Student extends User {
    public static final int MIN_YEAR = 1;
    public static final int MAX_YEAR = 4;

    private int year;
    private Transcript transcript;
    private List<Enrollment> currentEnrollments;

    public Student(String studentId, String name, String surname, String password, int year) {
        super(validateStudentId(studentId), name, surname, password);
        validateYear(year);
        this.year = year;
        this.transcript = new Transcript();
        this.currentEnrollments = new CopyOnWriteArrayList<>();
    }

    private static String validateStudentId(String studentId) {
        if (studentId == null || studentId.isBlank()) {
            throw new IllegalArgumentException("studentId cannot be null or blank");
        }
        return studentId;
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

    @Override
    public void setId(String id) {
        super.setId(validateStudentId(id));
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
     * Exposes passed (completed) courses with their latest passing letter grades as required by Section 1b.
     */
    public Map<Course, LetterGrade> getCompletedCourses() {
        Map<Course, LetterGrade> passed = new LinkedHashMap<>();
        for (Map.Entry<Course, LetterGrade> entry : transcript.getLatestGradesByCourse().entrySet()) {
            if (entry.getValue() != null && entry.getValue().isPassing()) {
                passed.put(entry.getKey(), entry.getValue());
            }
        }
        return Collections.unmodifiableMap(passed);
    }

    /**
     * Returns true if the student's latest grade in the given course is a passing grade.
     */
    public boolean hasPassedCourse(Course course) {
        if (course == null) {
            return false;
        }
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
     * Sums credits of all currently ACTIVE enrollments across all semesters.
     */
    public int getCurrentTotalCredits() {
        return sumActiveCredits(null);
    }

    /**
     * Sums credits of currently ACTIVE enrollments belonging to the given semester
     * (or all active enrollments if semester is null).
     */
    public int getCurrentTotalCredits(Semester semester) {
        return sumActiveCredits(semester);
    }

    private int sumActiveCredits(Semester semesterFilter) {
        int total = 0;
        for (Enrollment enrollment : currentEnrollments) {
            if (enrollment != null
                    && enrollment.getStatus() == EnrollmentStatus.ACTIVE
                    && enrollment.getSection() != null
                    && enrollment.getSection().getCourse() != null) {
                if (semesterFilter == null || semesterFilter.equals(enrollment.getSection().getSemester())) {
                    total += enrollment.getSection().getCourse().getCredits();
                }
            }
        }
        return total;
    }
}
