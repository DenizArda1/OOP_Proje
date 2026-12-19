package edu.ytu.obs.model;

import java.time.LocalDateTime;
import java.util.Objects;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 19.12.2026 — Corrected after review: added non-null/non-blank validation and volatile status visibility for lock-free thread-safe DataStore readers
public class Enrollment {
    private String enrollmentId;
    private Student student;
    private Section section;
    private LocalDateTime dateOfEnrollment;
    private volatile EnrollmentStatus status;

    public Enrollment(String enrollmentId, Student student, Section section,
                      LocalDateTime dateOfEnrollment, EnrollmentStatus status) {
        setEnrollmentId(enrollmentId);
        this.student = Objects.requireNonNull(student, "student cannot be null");
        this.section = Objects.requireNonNull(section, "section cannot be null");
        this.dateOfEnrollment = Objects.requireNonNull(dateOfEnrollment, "dateOfEnrollment cannot be null");
        this.status = Objects.requireNonNull(status, "status cannot be null");
    }

    public String getEnrollmentId() {
        return enrollmentId;
    }

    public void setEnrollmentId(String enrollmentId) {
        if (enrollmentId == null || enrollmentId.isBlank()) {
            throw new IllegalArgumentException("enrollmentId cannot be null or blank");
        }
        this.enrollmentId = enrollmentId;
    }

    public Student getStudent() {
        return student;
    }

    public void setStudent(Student student) {
        this.student = Objects.requireNonNull(student, "student cannot be null");
    }

    public Section getSection() {
        return section;
    }

    public void setSection(Section section) {
        this.section = Objects.requireNonNull(section, "section cannot be null");
    }

    public LocalDateTime getDateOfEnrollment() {
        return dateOfEnrollment;
    }

    public void setDateOfEnrollment(LocalDateTime dateOfEnrollment) {
        this.dateOfEnrollment = Objects.requireNonNull(dateOfEnrollment, "dateOfEnrollment cannot be null");
    }

    public EnrollmentStatus getStatus() {
        return status;
    }

    public void setStatus(EnrollmentStatus status) {
        this.status = Objects.requireNonNull(status, "status cannot be null");
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Enrollment that)) return false;
        return Objects.equals(enrollmentId, that.enrollmentId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(enrollmentId);
    }
}
