package edu.ytu.obs.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML stub & boilerplate generated
// AI: Claude Code (Sonnet 5.5, Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — non-negative credits check, read-only getPrerequisites, validated copying setPrerequisites, self/cycle rejection in addPrerequisite, volatile fields and copy-on-write prerequisites
// AI: Claude Code (Sonnet 5.6) — reviewed by Berrak Başak, 22.12.2026 — Corrected after review: blank title and target year outside 1..4 rejected; code trimmed and compared ignoring case
// AI: Claude Code (Opus 5.6) — reviewed by Berrak Başak, 22.12.2026 — Corrected after review: prerequisite check and write under one shared lock, so two threads cannot create a cycle or lose an addition
// AI: Claude Code (Opus 5.6) — reviewed by Berrak Başak, 22.12.2026 — Added removePrerequisite and a 30 credit limit; faster cycle check (visited set added back)
public class Course {
    public static final int MAX_CREDITS = 30;

    // One lock for all courses: a cycle involves several courses, so a lock per course would not prevent it.
    // Always the last lock taken (persistence lock -> Student -> Section.lock -> this); no other lock is taken inside.
    private static final Object PREREQUISITE_LOCK = new Object();

    private String courseCode;
    // volatile: changed by SectionManager under the write lock, read without a lock by enrollment rules and screens
    private volatile String title;
    private volatile int credits;
    private volatile int targetYear;
    // Never modified in place: every change publishes a new list, so lock-free readers see a complete list
    private volatile List<Course> prerequisites;

    public Course(String courseCode, String title, int credits, int targetYear) {
        validateTitle(title);
        validateCredits(credits);
        validateTargetYear(targetYear);
        this.courseCode = Keys.clean(courseCode);
        this.title = title;
        this.credits = credits;
        this.targetYear = targetYear;
        this.prerequisites = new ArrayList<>();
    }

    public String getCourseCode() {
        return courseCode;
    }

    public void setCourseCode(String courseCode) {
        this.courseCode = Keys.clean(courseCode);
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        validateTitle(title);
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
        validateTargetYear(targetYear);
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
        // Copied before locking, so the caller's list is not used while the lock is held.
        List<Course> requested = new ArrayList<>(prerequisites);
        synchronized (PREREQUISITE_LOCK) {
            List<Course> copy = new ArrayList<>();
            for (Course candidate : requested) {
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
    }

    // Adds a prerequisite (null/duplicate ignored); rejects itself and cycles such as A -> B -> A.
    public void addPrerequisite(Course course) {
        if (course == null) {
            return;
        }
        synchronized (PREREQUISITE_LOCK) {
            validateNoCycle(course);
            if (!this.prerequisites.contains(course)) {
                List<Course> copy = new ArrayList<>(this.prerequisites);
                copy.add(course);
                this.prerequisites = copy;
            }
        }
    }

    // Removes a prerequisite; a course that is not one is reported instead of being ignored.
    public void removePrerequisite(Course course) {
        synchronized (PREREQUISITE_LOCK) {
            List<Course> copy = new ArrayList<>(this.prerequisites);
            if (!copy.remove(course)) {
                throw new IllegalArgumentException(course + " is not a prerequisite of " + courseCode);
            }
            this.prerequisites = copy;
        }
    }

    // Call only while holding PREREQUISITE_LOCK.
    private void validateNoCycle(Course candidate) {
        if (this.equals(candidate)) {
            throw new IllegalArgumentException(
                    "A course cannot be its own prerequisite: " + courseCode);
        }
        if (candidate.requires(this, new HashSet<>())) {
            throw new IllegalArgumentException(
                    "Cyclic prerequisite: " + candidate.courseCode + " already requires " + courseCode);
        }
    }

    // AI: Claude Code (Sonnet 5.5) — reviewed by Berrak Başak, 19.12.2026 — Corrected after review: replaced the iterative chain search (Deque + visited set) with this recursive requires()
    // True if target appears anywhere in the prerequisite chain. visited keeps a course that is reached
    // along several paths from being searched again.
    private boolean requires(Course target, Set<Course> visited) {
        for (Course prerequisite : prerequisites) {
            if (prerequisite.equals(target)
                    || (visited.add(prerequisite) && prerequisite.requires(target, visited))) {
                return true;
            }
        }
        return false;
    }

    public static void validateTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("course title must not be blank");
        }
    }

    public static void validateTargetYear(int targetYear) {
        if (targetYear < Student.MIN_YEAR || targetYear > Student.MAX_YEAR) {
            throw new IllegalArgumentException("target year must be between " + Student.MIN_YEAR + " and "
                    + Student.MAX_YEAR + ": " + targetYear);
        }
    }

    // The upper bound also keeps credit sums from overflowing.
    public static void validateCredits(int credits) {
        if (credits < 0 || credits > MAX_CREDITS) {
            throw new IllegalArgumentException("credits must be between 0 and " + MAX_CREDITS + ": " + credits);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Course course)) return false;
        return Keys.same(courseCode, course.courseCode);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(Keys.fold(courseCode));
    }

    @Override
    public String toString() {
        return courseCode + " - " + title;
    }
}
