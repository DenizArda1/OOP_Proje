package edu.ytu.obs.rule;

import edu.ytu.obs.exception.EnrollmentException;
import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Student;

import java.util.Objects;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 19.12.2026 — No corrections after review; verified GPA >= 3.00 upper-year (year + 1) eligibility logic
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
                            + " (student year=" + student.getYear() + ", GPA=" + String.format("%.2f", gpa) + ")");
        }
    }
}
