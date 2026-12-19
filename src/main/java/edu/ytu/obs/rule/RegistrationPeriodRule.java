package edu.ytu.obs.rule;

import edu.ytu.obs.exception.EnrollmentException;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.Student;

import java.util.Objects;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 19.12.2026 — No corrections after review; verified open semester window validation
public class RegistrationPeriodRule implements EnrollmentRule {

    @Override
    public void validate(Student student, Section section) {
        Objects.requireNonNull(student, "student cannot be null");
        Objects.requireNonNull(section, "section cannot be null");
        Semester semester = section.getSemester();

        if (semester == null || !semester.isRegistrationOpen()) {
            throw new EnrollmentException("Registration is currently closed for the section's semester");
        }
    }
}
