package edu.ytu.obs.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.locks.ReentrantLock;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML stub & boilerplate generated
// AI: Claude Code (Sonnet 5.5) — reviewed by Berrak Başak, 19.12.2026 — Corrected after review: added a non-negative check to setEnrolledCount() (no upper bound, so the unsynchronized simulation can still exceed the quota) as requested by Berrak Başak; added non-null course/semester checks, quota validation (not negative or below enrolledCount), null-safe copying setTimeSlots(), read-only getTimeSlots() and addTimeSlot(); enrolledCount/isFull() locking intentionally left unchanged
public class Section {
    private String sectionId;
    private Course course;
    private Semester semester;
    private String instructorName;
    private int quota;
    private int enrolledCount;
    private List<TimeSlot> timeSlots;
    private Classroom classroom;
    private final ReentrantLock lock;

    public Section(String sectionId, Course course, Semester semester, String instructorName, int quota) {
        requireNotNull(course, "course");
        requireNotNull(semester, "semester");
        if (quota < 0) {
            throw new IllegalArgumentException("quota must not be negative: " + quota);
        }
        this.sectionId = sectionId;
        this.course = course;
        this.semester = semester;
        this.instructorName = instructorName;
        this.quota = quota;
        this.enrolledCount = 0;
        this.timeSlots = new ArrayList<>();
        this.lock = new ReentrantLock();
    }

    public String getSectionId() {
        return sectionId;
    }

    public void setSectionId(String sectionId) {
        this.sectionId = sectionId;
    }

    public Course getCourse() {
        return course;
    }

    public void setCourse(Course course) {
        requireNotNull(course, "course");
        this.course = course;
    }

    public Semester getSemester() {
        return semester;
    }

    public void setSemester(Semester semester) {
        requireNotNull(semester, "semester");
        this.semester = semester;
    }

    public String getInstructorName() {
        return instructorName;
    }

    public void setInstructorName(String instructorName) {
        this.instructorName = instructorName;
    }

    public int getQuota() {
        return quota;
    }

    public void setQuota(int quota) {
        // NOTE: enrolledCount is read without the section lock; pending the locking-scope decision.
        if (quota < 0) {
            throw new IllegalArgumentException("quota must not be negative: " + quota);
        }
        if (quota < enrolledCount) {
            throw new IllegalArgumentException(
                    "quota (" + quota + ") must not be lower than enrolled count (" + enrolledCount + ")");
        }
        this.quota = quota;
    }

    public int getEnrolledCount() {
        return enrolledCount;
    }

    public void setEnrolledCount(int enrolledCount) {
        // No upper bound on purpose: the unsynchronized simulation must be able to exceed the quota.
        if (enrolledCount < 0) {
            throw new IllegalArgumentException("enrolledCount must not be negative: " + enrolledCount);
        }
        this.enrolledCount = enrolledCount;
    }

    // Returns a read-only view of the time slots.
    public List<TimeSlot> getTimeSlots() {
        return Collections.unmodifiableList(timeSlots);
    }

    // Replaces the time slots with a copy of the given list (null list/element rejected).
    public void setTimeSlots(List<TimeSlot> timeSlots) {
        requireNotNull(timeSlots, "timeSlots");
        List<TimeSlot> copy = new ArrayList<>();
        for (TimeSlot slot : timeSlots) {
            requireNotNull(slot, "timeSlot");
            if (!copy.contains(slot)) {
                copy.add(slot);
            }
        }
        this.timeSlots = copy;
    }

    // Adds a time slot (null rejected, duplicate ignored).
    public void addTimeSlot(TimeSlot slot) {
        requireNotNull(slot, "timeSlot");
        if (!timeSlots.contains(slot)) {
            timeSlots.add(slot);
        }
    }

    public Classroom getClassroom() {
        return classroom;
    }

    public void setClassroom(Classroom classroom) {
        this.classroom = classroom;
    }

    public ReentrantLock getLock() {
        return lock;
    }

    public boolean isFull() {
        return enrolledCount >= quota;
    }

    private static void requireNotNull(Object value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + " must not be null");
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Section section)) return false;
        return Objects.equals(sectionId, section.sectionId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(sectionId);
    }
}
