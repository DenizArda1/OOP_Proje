package edu.ytu.obs.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.locks.ReentrantLock;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML stub & boilerplate generated
// AI: Claude Code (Sonnet 5.5, Opus 5.5) — reviewed by Berrak Başak, 19.12.2026 — validation, read-only time slots, section-lock setters, volatile fields, getOccupancy
// AI: Claude Code (Sonnet 5.5) — reviewed by Berrak Başak, 22.12.2026 — Corrected after review: the constructor rejects a null or blank section id
// AI: Claude Code (Sonnet 5.6) — reviewed by Berrak Başak, 22.12.2026 — Corrected after review: section id trimmed and compared ignoring case
// AI: Claude Code (Opus 5.6) — reviewed by Berrak Başak, 22.12.2026 — Overlapping time slots in one section are rejected
public class Section {
    private String sectionId;
    // volatile: changed by SectionManager, read without a lock by GUI screens
    private volatile Course course;
    private volatile Semester semester;
    private volatile String instructorName;
    // volatile: read without the lock by GUI screens; writes happen under the section lock
    private volatile int quota;
    private volatile int enrolledCount;
    // Never modified in place: every change publishes a new list, so lock-free readers see a complete list
    private volatile List<TimeSlot> timeSlots;
    private volatile Classroom classroom;
    private final ReentrantLock lock;

    // Quota and enrolled count read together under the section lock, so the pair is consistent.
    public record Occupancy(int enrolledCount, int quota) {
    }

    public Section(String sectionId, Course course, Semester semester, String instructorName, int quota) {
        if (sectionId == null || sectionId.isBlank()) {
            throw new IllegalArgumentException("section id must not be blank");
        }
        requireNotNull(course, "course");
        requireNotNull(semester, "semester");
        if (quota < 0) {
            throw new IllegalArgumentException("quota must not be negative: " + quota);
        }
        this.sectionId = Keys.clean(sectionId);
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
        this.sectionId = Keys.clean(sectionId);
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

    // Takes the section lock so the enrolledCount check and the write cannot interleave with an enrollment.
    public void setQuota(int quota) {
        if (quota < 0) {
            throw new IllegalArgumentException("quota must not be negative: " + quota);
        }
        lock.lock();
        try {
            if (quota < enrolledCount) {
                throw new IllegalArgumentException(
                        "quota (" + quota + ") must not be lower than enrolled count (" + enrolledCount + ")");
            }
            this.quota = quota;
        } finally {
            lock.unlock();
        }
    }

    public int getEnrolledCount() {
        return enrolledCount;
    }

    public void setEnrolledCount(int enrolledCount) {
        // AI: Claude Code (Sonnet 5.5) — reviewed by Berrak Başak, 19.12.2026 — Corrected after review: added this non-negative check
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

    // Replaces the time slots with a copy of the given list (null list/element and overlapping slots rejected).
    public void setTimeSlots(List<TimeSlot> timeSlots) {
        requireNotNull(timeSlots, "timeSlots");
        List<TimeSlot> copy = new ArrayList<>();
        for (TimeSlot slot : timeSlots) {
            requireNotNull(slot, "timeSlot");
            if (!copy.contains(slot)) {
                rejectOverlap(copy, slot);
                copy.add(slot);
            }
        }
        lock.lock();
        try {
            this.timeSlots = copy;
        } finally {
            lock.unlock();
        }
    }

    // Adds a time slot (null and overlap rejected, duplicate ignored) by publishing a new list.
    // The lock keeps two concurrent additions from losing one another.
    public void addTimeSlot(TimeSlot slot) {
        requireNotNull(slot, "timeSlot");
        lock.lock();
        try {
            if (timeSlots.contains(slot)) {
                return;
            }
            rejectOverlap(timeSlots, slot);
            List<TimeSlot> copy = new ArrayList<>(timeSlots);
            copy.add(slot);
            this.timeSlots = copy;
        } finally {
            lock.unlock();
        }
    }

    private static void rejectOverlap(List<TimeSlot> existing, TimeSlot slot) {
        for (TimeSlot other : existing) {
            if (other.overlapsWith(slot)) {
                throw new IllegalArgumentException("time slots of a section must not overlap: " + other + " and " + slot);
            }
        }
    }

    public Classroom getClassroom() {
        return classroom;
    }

    public void setClassroom(Classroom classroom) {
        lock.lock();
        try {
            this.classroom = classroom;
        } finally {
            lock.unlock();
        }
    }

    // Reads quota and enrolledCount together under the section lock.
    public Occupancy getOccupancy() {
        lock.lock();
        try {
            return new Occupancy(enrolledCount, quota);
        } finally {
            lock.unlock();
        }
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
        return Keys.same(sectionId, section.sectionId);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(Keys.fold(sectionId));
    }
}
