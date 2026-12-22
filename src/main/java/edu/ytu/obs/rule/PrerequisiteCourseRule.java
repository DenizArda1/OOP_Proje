package edu.ytu.obs.rule;

import edu.ytu.obs.exception.EnrollmentException;
import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.Enrollment;
import edu.ytu.obs.model.EnrollmentStatus;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.Student;

import java.util.Objects;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 22.12.2026 — Corrected after review: scoped duplicate ACTIVE course check to the candidate section's semester
public class PrerequisiteCourseRule implements EnrollmentRule {

    @Override
    public void validate(Student student, Section section) {
        Objects.requireNonNull(student, "student cannot be null");
        Objects.requireNonNull(section, "section cannot be null");
        Course targetCourse = Objects.requireNonNull(section.getCourse(), "section course cannot be null");
        Semester targetSemester = section.getSemester();

        // Block duplicate ACTIVE enrollment in the same course during the same semester
        for (Enrollment enrollment : student.getCurrentEnrollments()) {
            if (enrollment != null
                    && enrollment.getStatus() == EnrollmentStatus.ACTIVE
                    && enrollment.getSection() != null
                    && Objects.equals(targetSemester, enrollment.getSection().getSemester())
                    && targetCourse.equals(enrollment.getSection().getCourse())) {
                throw new EnrollmentException(
                        "Student is already actively enrolled in course: " + targetCourse.getCourseCode());
            }
        }

        // Verify all prerequisite courses have been passed (latest grade >= DC).
        // Repeating a previously failed (or passed) course is allowed as long as its own prerequisites are met.
        for (Course prerequisite : targetCourse.getPrerequisites()) {
            if (!student.hasPassedCourse(prerequisite)) {
                throw new EnrollmentException(
                        "Prerequisite not met for " + targetCourse.getCourseCode()
                                + ": must pass " + prerequisite.getCourseCode());
            }
        }
    }
}
