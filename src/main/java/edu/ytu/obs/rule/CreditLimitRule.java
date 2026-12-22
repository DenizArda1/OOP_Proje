package edu.ytu.obs.rule;

import edu.ytu.obs.exception.EnrollmentException;
import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Student;

import java.util.Objects;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 22.12.2026 — Corrected after review: scoped 28-credit limit check to the target section's semester
public class CreditLimitRule implements EnrollmentRule {
    public static final int DEFAULT_MAX_CREDITS = 28;

    private final int maxCredits;

    public CreditLimitRule() {
        this(DEFAULT_MAX_CREDITS);
    }

    public CreditLimitRule(int maxCredits) {
        if (maxCredits <= 0) {
            throw new IllegalArgumentException("maxCredits must be positive");
        }
        this.maxCredits = maxCredits;
    }

    public int getMaxCredits() {
        return maxCredits;
    }

    @Override
    public void validate(Student student, Section section) {
        Objects.requireNonNull(student, "student cannot be null");
        Objects.requireNonNull(section, "section cannot be null");
        Course course = Objects.requireNonNull(section.getCourse(), "section course cannot be null");

        int currentSemesterCredits = student.getCurrentTotalCredits(section.getSemester());
        int projectedCredits = currentSemesterCredits + course.getCredits();
        if (projectedCredits > maxCredits) {
            throw new EnrollmentException(
                    "Credit limit exceeded: projected " + projectedCredits + " credits exceeds maximum " + maxCredits);
        }
    }
}
