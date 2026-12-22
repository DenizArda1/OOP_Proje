package edu.ytu.obs.rule;

import edu.ytu.obs.exception.EnrollmentException;
import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Student;

import java.util.Locale;
import java.util.Objects;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 22.12.2026 — Corrected after review: enforced Locale.US formatting for GPA in exception messages
public class YearRule implements EnrollmentRule {
    public static final double UPPER_YEAR_MIN_GPA = 3.00;

    @Override
    public void validate(Student student, Section section) {
        Objects.requireNonNull(student, "student cannot be null");
        Objects.requireNonNull(section, "section cannot be null");
        Course course = Objects.requireNonNull(section.getCourse(), "section course cannot be null");

        double gpa = student.getTranscript().computeGpa();
        int maxAllowedYear = (gpa >= UPPER_YEAR_MIN_GPA) ? (student.getYear() + 1) : student.getYear();

        if (course.getTargetYear() > maxAllowedYear) {
            throw new EnrollmentException(
                    "Year rule violation for " + course.getCourseCode()
                            + ": course year " + course.getTargetYear()
                            + " exceeds allowed year " + maxAllowedYear
                            + " (student year=" + student.getYear() + ", GPA=" + String.format(Locale.US, "%.2f", gpa) + ")");
        }
    }
}
