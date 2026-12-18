package edu.ytu.obs.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML stub & boilerplate generated
// AI: Claude Code (Sonnet 5.5) — reviewed by Berrak Başak, 19.12.2026 — Corrected after review: replaced the iterative prerequisite-chain search (Deque + visited set) with a simpler recursive requires() as requested by Berrak Başak; added non-negative credits check (setter and constructor), read-only getPrerequisites(), null-safe copying setPrerequisites(), and self/cyclic prerequisite rejection in addPrerequisite()
public class Course {
    private String courseCode;
    private String title;
    private int credits;
    private int targetYear;
    private List<Course> prerequisites;

    public Course(String courseCode, String title, int credits, int targetYear) {
        validateCredits(credits);
        this.courseCode = courseCode;
        this.title = title;
        this.credits = credits;
        this.targetYear = targetYear;
        this.prerequisites = new ArrayList<>();
    }

    public String getCourseCode() {
        return courseCode;
    }

    public void setCourseCode(String courseCode) {
        this.courseCode = courseCode;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public int getCredits() {
        return credits;
    }

    public void setCredits(int credits) {
        validateCredits(credits);
        this.credits = credits;
    }

    public int getTargetYear() {
        return targetYear;
    }

    public void setTargetYear(int targetYear) {
        this.targetYear = targetYear;
    }

    // Returns a read-only view of the prerequisites.
    public List<Course> getPrerequisites() {
        return Collections.unmodifiableList(prerequisites);
    }

    // Replaces the prerequisites with a validated copy; on failure the old list is kept.
    public void setPrerequisites(List<Course> prerequisites) {
        if (prerequisites == null) {
            throw new IllegalArgumentException("prerequisites must not be null");
        }
        List<Course> copy = new ArrayList<>();
        for (Course candidate : prerequisites) {
            if (candidate == null) {
                throw new IllegalArgumentException("prerequisites must not contain null");
            }
            validateNoCycle(candidate);
            if (!copy.contains(candidate)) {
                copy.add(candidate);
            }
        }
        this.prerequisites = copy;
    }

    // Adds a prerequisite (null/duplicate ignored); rejects itself and cycles such as A -> B -> A.
    public void addPrerequisite(Course course) {
        if (course == null) {
            return;
        }
        validateNoCycle(course);
        if (!this.prerequisites.contains(course)) {
            this.prerequisites.add(course);
        }
    }

    private void validateNoCycle(Course candidate) {
        if (this.equals(candidate)) {
            throw new IllegalArgumentException(
                    "A course cannot be its own prerequisite: " + courseCode);
        }
        if (candidate.requires(this)) {
            throw new IllegalArgumentException(
                    "Cyclic prerequisite: " + candidate.courseCode + " already requires " + courseCode);
        }
    }

    // True if target appears anywhere in the prerequisite chain.
    private boolean requires(Course target) {
        for (Course prerequisite : prerequisites) {
            if (prerequisite.equals(target) || prerequisite.requires(target)) {
                return true;
            }
        }
        return false;
    }

    private static void validateCredits(int credits) {
        if (credits < 0) {
            throw new IllegalArgumentException("credits must not be negative: " + credits);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Course course)) return false;
        return Objects.equals(courseCode, course.courseCode);
    }

    @Override
    public int hashCode() {
        return Objects.hash(courseCode);
    }

    @Override
    public String toString() {
        return courseCode + " - " + title;
    }
}
