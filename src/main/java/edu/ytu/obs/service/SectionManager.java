package edu.ytu.obs.service;

import edu.ytu.obs.exception.SectionNotFoundException;
import edu.ytu.obs.model.Classroom;
import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.Enrollment;
import edu.ytu.obs.model.EnrollmentStatus;
import edu.ytu.obs.model.Keys;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.Student;
import edu.ytu.obs.model.TimeSlot;
import edu.ytu.obs.persistence.DataStore;
import edu.ytu.obs.persistence.FilePersistenceManager;
import edu.ytu.obs.rule.CreditLimitRule;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML service stub generated
// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — section create/update/delete, classroom assignment and capacity change with locking; course update, prerequisites and registration period
// AI: Claude Code (Sonnet 5.5, 5.6) — reviewed by Berrak Başak, 22.12.2026 — Corrected after review: registered semester required; deleted section count reset; updates return affected students
// AI: Claude Code (Opus 5.6) — reviewed by Berrak Başak, 22.12.2026 — Added createSemester, removePrerequisite, unassignClassroom; fixed locking and the credit warning
public class SectionManager {
    private final DataStore dataStore;
    private final TimetableConflictChecker conflictChecker;

    // Changes under the read lock run one at a time. Order: persistence lock -> this lock -> one section lock.
    // Static: two managers on the same store must not get past each other's duplicate and conflict checks.
    private static final ReentrantLock MANAGER_LOCK = new ReentrantLock();

    public SectionManager(DataStore dataStore, TimetableConflictChecker conflictChecker) {
        this.dataStore = dataStore;
        this.conflictChecker = conflictChecker;
    }

    // Rejects a duplicate ID.
    public Section createSection(String id, Course course, Semester semester, String instructorName, int quota) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("section id must not be blank");
        }
        Lock readLock = readLock();
        readLock.lock();
        try {
            MANAGER_LOCK.lock();
            try {
                if (findSection(id) != null) {
                    throw new IllegalArgumentException("a section with id " + id + " already exists");
                }
                Section section = new Section(id, requireCourse(course), requireSemester(semester), instructorName, quota);
                dataStore.getSections().add(section);
                return section;
            } finally {
                MANAGER_LOCK.unlock();
            }
        } finally {
            readLock.unlock();
        }
    }

    // AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 19.12.2026 — Corrected after review: added createCourse and createClassroom so each course and classroom exists once
    // Rejects a duplicate course code.
    public Course createCourse(String code, String title, int credits, int targetYear) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("course code must not be blank");
        }
        // courses.csv separates prerequisite codes with a semicolon.
        if (code.contains(";")) {
            throw new IllegalArgumentException("course code must not contain a semicolon: " + code);
        }
        Lock readLock = readLock();
        readLock.lock();
        try {
            MANAGER_LOCK.lock();
            try {
                Course course = new Course(code, title, credits, targetYear);
                if (dataStore.getCourses().contains(course)) {
                    throw new IllegalArgumentException("a course with code " + code + " already exists");
                }
                dataStore.getCourses().add(course);
                return course;
            } finally {
                MANAGER_LOCK.unlock();
            }
        } finally {
            readLock.unlock();
        }
    }

    // Rejects a duplicate name. Registration stays closed until setRegistrationPeriod is called.
    public Semester createSemester(String name) {
        Semester semester = new Semester(name, null, null);
        Lock readLock = readLock();
        readLock.lock();
        try {
            MANAGER_LOCK.lock();
            try {
                if (dataStore.getSemesters().contains(semester)) {
                    throw new IllegalArgumentException("semester " + semester.getName() + " already exists");
                }
                dataStore.getSemesters().add(semester);
                return semester;
            } finally {
                MANAGER_LOCK.unlock();
            }
        } finally {
            readLock.unlock();
        }
    }

    // Rejects a classroom with the same roomId and building.
    public Classroom createClassroom(String roomId, int capacity, String building) {
        if (roomId == null || roomId.isBlank()) {
            throw new IllegalArgumentException("room id must not be blank");
        }
        if (capacity < 0) {
            throw new IllegalArgumentException("capacity must not be negative: " + capacity);
        }
        Lock readLock = readLock();
        readLock.lock();
        try {
            MANAGER_LOCK.lock();
            try {
                Classroom classroom = new Classroom(roomId, capacity, building);
                if (dataStore.getClassrooms().contains(classroom)) {
                    throw new IllegalArgumentException("classroom " + roomId + " in " + building
                            + " already exists");
                }
                dataStore.getClassrooms().add(classroom);
                return classroom;
            } finally {
                MANAGER_LOCK.unlock();
            }
        } finally {
            readLock.unlock();
        }
    }

    // Copies quota, instructor, time slots; course/semester only with no enrollments. Rejects classroom conflicts.
    // A student conflict does not reject the change; the students who now have one are returned so staff can be told.
    // Under the write lock: an enrollment into another section reads this section's times without its lock, so with
    // the read lock neither side would see the conflict. Do not call while holding the read or manager lock.
    public List<Student> updateSection(Section section) {
        requireNotNull(section, "section");
        Lock writeLock = FilePersistenceManager.getInstance().getRwLock().writeLock();
        writeLock.lock();
        try {
            Section target = requireSection(section.getSectionId());
            // AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 19.12.2026 — Corrected after review: reject the registered object
            // Its fields may already have been changed without any check.
            if (section == target) {
                throw new IllegalArgumentException(
                        "updateSection needs a new Section object, not the registered one");
            }
            Course course = requireCourse(section.getCourse());
            Semester semester = requireSemester(section.getSemester());
            rejectClassroomConflicts(proposal(target.getSectionId(), course,
                    semester, section.getTimeSlots(), target.getClassroom()));
            boolean timesChange = !target.getTimeSlots().equals(section.getTimeSlots())
                    || !target.getSemester().equals(semester);
            // The section lock keeps getOccupancy callers from seeing a half-made change.
            ReentrantLock sectionLock = target.getLock();
            sectionLock.lock();
            try {
                // All checks first, so a rejected update changes nothing.
                boolean courseOrSemesterChanges = target.getCourse() != course
                        || !target.getSemester().equals(semester);
                if (courseOrSemesterChanges && target.getEnrolledCount() > 0) {
                    throw new IllegalStateException("course and semester cannot change while section "
                            + target.getSectionId() + " has enrolled students");
                }
                int newQuota = section.getQuota();
                if (newQuota < target.getEnrolledCount()) {
                    throw new IllegalArgumentException("quota (" + newQuota
                            + ") must not be lower than enrolled count (" + target.getEnrolledCount() + ")");
                }
                Classroom room = target.getClassroom();
                if (room != null && newQuota > room.getCapacity()) {
                    throw new IllegalArgumentException("quota (" + newQuota
                            + ") must not exceed the capacity of classroom " + room.getRoomId()
                            + " (" + room.getCapacity() + ")");
                }

                target.setCourse(course);
                target.setSemester(semester);
                target.setInstructorName(section.getInstructorName());
                target.setQuota(newQuota);
                target.setTimeSlots(section.getTimeSlots());
            } finally {
                sectionLock.unlock();
            }
            return timesChange ? studentsWithConflict(target) : List.of();
        } finally {
            writeLock.unlock();
        }
    }

    private List<Student> studentsWithConflict(Section changed) {
        List<Student> affected = new ArrayList<>();
        for (Enrollment enrollment : dataStore.getEnrollments()) {
            Student student = enrollment.getStudent();
            if (enrollment.getStatus() != EnrollmentStatus.ACTIVE || enrollment.getSection() != changed
                    || affected.contains(student)) {
                continue;
            }
            // The checker also lists the changed section itself.
            if (conflictChecker.findStudentConflicts(student, changed).stream().anyMatch(other -> other != changed)) {
                affected.add(student);
            }
        }
        return affected;
    }

    // Drops the active enrollments and returns them. No student lock: it would reverse the enrollment lock order.
    public List<Enrollment> deleteSection(String sectionId) {
        Lock readLock = readLock();
        readLock.lock();
        try {
            MANAGER_LOCK.lock();
            try {
                Section target = requireSection(sectionId);
                ReentrantLock sectionLock = target.getLock();
                sectionLock.lock();
                try {
                    List<Enrollment> dropped = new ArrayList<>();
                    for (Enrollment enrollment : dataStore.getEnrollments()) {
                        if (enrollment.getStatus() == EnrollmentStatus.ACTIVE
                                && target.equals(enrollment.getSection())) {
                            enrollment.setStatus(EnrollmentStatus.DROPPED);
                            dropped.add(enrollment);
                        }
                    }
                    dataStore.getSections().remove(target);
                    // The deleted object may still be held by a screen; do not leave it showing the old count.
                    target.setEnrolledCount(0);
                    return dropped;
                } finally {
                    sectionLock.unlock();
                }
            } finally {
                MANAGER_LOCK.unlock();
            }
        } finally {
            readLock.unlock();
        }
    }

    // Rejects a classroom smaller than the quota or already used at an overlapping time.
    public void assignClassroom(Section section, Classroom requested) {
        requireNotNull(section, "section");
        requireNotNull(requested, "classroom");
        Lock readLock = readLock();
        readLock.lock();
        try {
            MANAGER_LOCK.lock();
            try {
                Section target = requireSection(section.getSectionId());
                Classroom classroom = requireClassroom(requested);
                rejectClassroomConflicts(proposal(target.getSectionId(), target.getCourse(),
                        target.getSemester(), target.getTimeSlots(), classroom));
                ReentrantLock sectionLock = target.getLock();
                sectionLock.lock();
                try {
                    if (classroom.getCapacity() < target.getQuota()) {
                        throw new IllegalArgumentException("classroom " + classroom.getRoomId() + " capacity ("
                                + classroom.getCapacity() + ") is lower than the quota of section "
                                + target.getSectionId() + " (" + target.getQuota() + ")");
                    }
                    target.setClassroom(classroom);
                } finally {
                    sectionLock.unlock();
                }
            } finally {
                MANAGER_LOCK.unlock();
            }
        } finally {
            readLock.unlock();
        }
    }

    // Takes the section out of its classroom, for example before moving it to another time and room.
    public void unassignClassroom(Section section) {
        requireNotNull(section, "section");
        Lock readLock = readLock();
        readLock.lock();
        try {
            MANAGER_LOCK.lock();
            try {
                requireSection(section.getSectionId()).setClassroom(null);
            } finally {
                MANAGER_LOCK.unlock();
            }
        } finally {
            readLock.unlock();
        }
    }

    // Under the write lock. Do not call while holding the read lock or the manager lock: it would deadlock.
    public void changeClassroomCapacity(Classroom requested, int newCapacity) {
        requireNotNull(requested, "classroom");
        if (newCapacity < 0) {
            throw new IllegalArgumentException("capacity must not be negative: " + newCapacity);
        }
        Lock writeLock = FilePersistenceManager.getInstance().getRwLock().writeLock();
        writeLock.lock();
        try {
            Classroom classroom = requireClassroom(requested);
            for (Section section : dataStore.getSections()) {
                if (classroom.equals(section.getClassroom()) && section.getQuota() > newCapacity) {
                    throw new IllegalArgumentException("capacity (" + newCapacity
                            + ") is lower than the quota of section " + section.getSectionId()
                            + " (" + section.getQuota() + ")");
                }
            }
            classroom.setCapacity(newCapacity);
        } finally {
            writeLock.unlock();
        }
    }

    // Under the write lock: enrollment rules read title, credits and year. Do not call while holding the read or manager lock.
    // A higher credit value is accepted; the students it pushes past the credit limit are returned.
    public List<Student> updateCourse(Course requested, String title, int credits, int targetYear) {
        requireNotNull(requested, "course");
        // Checked before anything is written, so a rejected update changes nothing.
        Course.validateTitle(title);
        Course.validateTargetYear(targetYear);
        Course.validateCredits(credits);
        Lock writeLock = FilePersistenceManager.getInstance().getRwLock().writeLock();
        writeLock.lock();
        try {
            Course course = requireCourse(requested);
            boolean creditsGrow = credits > course.getCredits();
            course.setTitle(title);
            course.setCredits(credits);
            course.setTargetYear(targetYear);
            return creditsGrow ? studentsOverCreditLimit(course) : List.of();
        } finally {
            writeLock.unlock();
        }
    }

    // The limit applies to one semester, as in CreditLimitRule.
    private List<Student> studentsOverCreditLimit(Course course) {
        List<Student> over = new ArrayList<>();
        for (Enrollment enrollment : dataStore.getEnrollments()) {
            Student student = enrollment.getStudent();
            if (enrollment.getStatus() == EnrollmentStatus.ACTIVE && enrollment.getSection().getCourse() == course
                    && !over.contains(student)
                    && student.getCurrentTotalCredits(enrollment.getSection().getSemester())
                    > CreditLimitRule.DEFAULT_MAX_CREDITS) {
                over.add(student);
            }
        }
        return over;
    }

    // Under the write lock; a cycle (A needs B, B needs A) is rejected by Course.
    public void addPrerequisite(Course requested, Course requestedPrerequisite) {
        requireNotNull(requested, "course");
        requireNotNull(requestedPrerequisite, "prerequisite");
        Lock writeLock = FilePersistenceManager.getInstance().getRwLock().writeLock();
        writeLock.lock();
        try {
            requireCourse(requested).addPrerequisite(requireCourse(requestedPrerequisite));
        } finally {
            writeLock.unlock();
        }
    }

    // Under the write lock, like addPrerequisite.
    public void removePrerequisite(Course requested, Course requestedPrerequisite) {
        requireNotNull(requested, "course");
        requireNotNull(requestedPrerequisite, "prerequisite");
        Lock writeLock = FilePersistenceManager.getInstance().getRwLock().writeLock();
        writeLock.lock();
        try {
            requireCourse(requested).removePrerequisite(requestedPrerequisite);
        } finally {
            writeLock.unlock();
        }
    }

    // Under the write lock: the registration rule reads these dates during enrollment.
    public void setRegistrationPeriod(Semester requested, LocalDate start, LocalDate end) {
        requireNotNull(requested, "semester");
        requireNotNull(start, "start");
        requireNotNull(end, "end");
        if (end.isBefore(start)) {
            throw new IllegalArgumentException("registration end " + end + " is before start " + start);
        }
        Lock writeLock = FilePersistenceManager.getInstance().getRwLock().writeLock();
        writeLock.lock();
        try {
            Semester semester = null;
            for (Semester registered : dataStore.getSemesters()) {
                if (registered.equals(requested)) {
                    semester = registered;
                }
            }
            if (semester == null) {
                throw new IllegalArgumentException("unknown semester " + requested.getName());
            }
            semester.setRegistrationStart(start);
            semester.setRegistrationEnd(end);
        } finally {
            writeLock.unlock();
        }
    }

    // AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 19.12.2026 — Corrected after review: classroom conflicts are rejected instead of returned (this and rejectClassroomConflicts)
    // An unregistered copy with the new values; the checker skips the registered section (same ID).
    private static Section proposal(String id, Course course, Semester semester,
                                    List<TimeSlot> timeSlots, Classroom classroom) {
        Section proposal = new Section(id, course, semester, null, 0);
        proposal.setTimeSlots(timeSlots);
        proposal.setClassroom(classroom);
        return proposal;
    }

    // Sections without a classroom cannot conflict, and the checker rejects them.
    private void rejectClassroomConflicts(Section proposal) {
        if (proposal.getClassroom() == null) {
            return;
        }
        List<Section> withClassroom = new ArrayList<>();
        for (Section other : dataStore.getSections()) {
            if (other.getClassroom() != null) {
                withClassroom.add(other);
            }
        }
        List<Section> conflicts = conflictChecker.findClassroomConflicts(proposal, withClassroom);
        if (!conflicts.isEmpty()) {
            List<String> ids = new ArrayList<>();
            for (Section conflict : conflicts) {
                ids.add(conflict.getSectionId());
            }
            throw new IllegalArgumentException("classroom " + proposal.getClassroom().getRoomId()
                    + " is already used at an overlapping time by " + ids);
        }
    }

    // AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 19.12.2026 — Corrected after review: use the registered classroom and course objects
    // Always the registered object, so every section shares one object per classroom.
    private Classroom requireClassroom(Classroom requested) {
        for (Classroom classroom : dataStore.getClassrooms()) {
            if (classroom.equals(requested)) {
                return classroom;
            }
        }
        throw new IllegalArgumentException("classroom " + requested.getRoomId() + " in "
                + requested.getBuilding() + " is not registered; create it with createClassroom first");
    }

    // Always the registered object, so every section shares one object per course.
    private Course requireCourse(Course requested) {
        requireNotNull(requested, "course");
        for (Course course : dataStore.getCourses()) {
            if (course.equals(requested)) {
                return course;
            }
        }
        throw new IllegalArgumentException("course " + requested.getCourseCode()
                + " is not registered; create it with createCourse first");
    }

    // Always the registered object, so a section never holds a semester the admin screen cannot manage.
    private Semester requireSemester(Semester requested) {
        requireNotNull(requested, "semester");
        for (Semester semester : dataStore.getSemesters()) {
            if (semester.equals(requested)) {
                return semester;
            }
        }
        throw new IllegalArgumentException("semester " + requested.getName() + " is not registered");
    }

    private Section requireSection(String sectionId) {
        Section section = findSection(sectionId);
        if (section == null) {
            throw new SectionNotFoundException("Section does not exist in DataStore: " + sectionId);
        }
        return section;
    }

    private Section findSection(String sectionId) {
        for (Section section : dataStore.getSections()) {
            if (sectionId != null && Keys.same(section.getSectionId(), sectionId)) {
                return section;
            }
        }
        return null;
    }

    private static Lock readLock() {
        return FilePersistenceManager.getInstance().getRwLock().readLock();
    }

    private static void requireNotNull(Object value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + " must not be null");
        }
    }
}
