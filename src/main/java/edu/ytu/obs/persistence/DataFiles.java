package edu.ytu.obs.persistence;

import edu.ytu.obs.model.Classroom;
import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.DayOfWeek;
import edu.ytu.obs.model.Enrollment;
import edu.ytu.obs.model.EnrollmentStatus;
import edu.ytu.obs.model.LetterGrade;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.Staff;
import edu.ytu.obs.model.Student;
import edu.ytu.obs.model.TimeSlot;
import edu.ytu.obs.model.TranscriptEntry;
import edu.ytu.obs.service.SectionManager;
import edu.ytu.obs.service.TimetableConflictChecker;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — turns the DataStore into the eight CSV files and back, rejecting broken rows
final class DataFiles {
    static final String SEMESTERS = "semesters.csv";
    static final String CLASSROOMS = "classrooms.csv";
    static final String COURSES = "courses.csv";
    static final String SECTIONS = "sections.csv";
    static final String STUDENTS = "students.csv";
    static final String STAFF = "staff.csv";
    static final String ENROLLMENTS = "enrollments.csv";
    static final String TRANSCRIPTS = "transcripts.csv";

    // File name -> header, in load order (a file only refers to files before it).
    static final Map<String, List<String>> HEADERS = new LinkedHashMap<>();

    static {
        HEADERS.put(SEMESTERS, List.of("name", "registrationStart", "registrationEnd"));
        HEADERS.put(CLASSROOMS, List.of("roomId", "building", "capacity"));
        HEADERS.put(COURSES, List.of("courseCode", "title", "credits", "targetYear", "prerequisites"));
        HEADERS.put(SECTIONS, List.of("sectionId", "courseCode", "semester", "instructorName", "quota",
                "roomId", "building", "timeSlots"));
        HEADERS.put(STUDENTS, List.of("studentId", "name", "surname", "passwordHash", "year"));
        HEADERS.put(STAFF, List.of("id", "name", "surname", "passwordHash", "title"));
        HEADERS.put(ENROLLMENTS, List.of("enrollmentId", "studentId", "sectionId", "dateOfEnrollment", "status"));
        HEADERS.put(TRANSCRIPTS, List.of("studentId", "courseCode", "grade"));
    }

    // A row that was not loaded, with the reason.
    record Rejected(String file, int lineNumber, String reason, String raw) {
    }

    private DataFiles() {
    }

    // ---------- save ----------

    // Returns file name -> file text. Call it under the persistence write lock.
    static Map<String, String> render(DataStore store) {
        Map<String, List<List<String>>> rows = new LinkedHashMap<>();
        for (String file : HEADERS.keySet()) {
            rows.put(file, new ArrayList<>());
        }
        for (Semester s : store.getSemesters()) {
            rows.get(SEMESTERS).add(List.of(text(s.getName()), date(s.getRegistrationStart()),
                    date(s.getRegistrationEnd())));
        }
        for (Classroom c : store.getClassrooms()) {
            rows.get(CLASSROOMS).add(List.of(text(c.getRoomId()), text(c.getBuilding()),
                    String.valueOf(c.getCapacity())));
        }
        for (Course c : store.getCourses()) {
            List<String> prerequisites = new ArrayList<>();
            for (Course p : c.getPrerequisites()) {
                prerequisites.add(p.getCourseCode());
            }
            rows.get(COURSES).add(List.of(text(c.getCourseCode()), text(c.getTitle()), String.valueOf(c.getCredits()),
                    String.valueOf(c.getTargetYear()), String.join(";", prerequisites)));
        }
        Set<Section> registeredSections = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Section s : store.getSections()) {
            registeredSections.add(s);
            Classroom room = s.getClassroom();
            List<String> slots = new ArrayList<>();
            for (TimeSlot t : s.getTimeSlots()) {
                slots.add(t.getDay() + " " + t.getStartHour() + "-" + t.getEndHour());
            }
            rows.get(SECTIONS).add(List.of(text(s.getSectionId()), s.getCourse().getCourseCode(),
                    text(s.getSemester().getName()), text(s.getInstructorName()), String.valueOf(s.getQuota()),
                    room == null ? "" : text(room.getRoomId()), room == null ? "" : text(room.getBuilding()),
                    String.join(";", slots)));
        }
        for (Student s : store.getStudents()) {
            rows.get(STUDENTS).add(List.of(text(s.getStudentId()), text(s.getName()), text(s.getSurname()),
                    text(s.getPassword()), String.valueOf(s.getYear())));
            for (TranscriptEntry e : s.getTranscript().getEntries()) {
                rows.get(TRANSCRIPTS).add(List.of(text(s.getStudentId()), e.getCourse().getCourseCode(),
                        e.getGrade().name()));
            }
        }
        for (Staff s : store.getStaffMembers()) {
            rows.get(STAFF).add(List.of(text(s.getId()), text(s.getName()), text(s.getSurname()),
                    text(s.getPassword()), text(s.getTitle())));
        }
        for (Enrollment e : store.getEnrollments()) {
            // Enrollments of a deleted section are left out. Identity, not equals: a new section may reuse the ID.
            if (!registeredSections.contains(e.getSection())) {
                continue;
            }
            rows.get(ENROLLMENTS).add(List.of(text(e.getEnrollmentId()), text(e.getStudent().getStudentId()),
                    text(e.getSection().getSectionId()), e.getDateOfEnrollment().toString(), e.getStatus().name()));
        }

        Map<String, String> files = new LinkedHashMap<>();
        for (Map.Entry<String, List<List<String>>> entry : rows.entrySet()) {
            StringBuilder content = new StringBuilder(Csv.line(HEADERS.get(entry.getKey())));
            for (List<String> row : entry.getValue()) {
                content.append(Csv.line(row));
            }
            files.put(entry.getKey(), content.toString());
        }
        return files;
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }

    private static String date(LocalDate value) {
        return value == null ? "" : value.toString();
    }

    // ---------- load ----------

    // Fills an empty store from file name -> file text (a missing file counts as empty) and returns the rejected rows.
    // Call it under the persistence write lock. Courses, classrooms and sections are created through SectionManager,
    // so each exists once; time slots and classrooms are then set directly, so data saved with a conflict still loads
    // and shows up in the report.
    static List<Rejected> load(DataStore store, Map<String, String> files) {
        Loader loader = new Loader(store, files);
        loader.semesters();
        loader.classrooms();
        loader.courses();
        loader.sections();
        loader.students();
        loader.staff();
        loader.enrollments();
        loader.transcripts();
        loader.countActiveEnrollments();
        return loader.rejected;
    }

    private static final class Loader {
        private final DataStore store;
        private final Map<String, String> files;
        private final SectionManager manager;
        private final List<Rejected> rejected = new ArrayList<>();
        private final Map<String, Semester> semesters = new HashMap<>();
        private final Map<String, Section> sections = new HashMap<>();
        private final Map<String, Student> students = new HashMap<>();
        private final Set<String> staffIds = new HashSet<>();
        private final Set<String> enrollmentIds = new HashSet<>();

        Loader(DataStore store, Map<String, String> files) {
            this.store = store;
            this.files = files;
            this.manager = new SectionManager(store, new TimetableConflictChecker());
        }

        // Rows of a file without its header; a row with the wrong number of columns is rejected here.
        private List<Csv.Row> rows(String file) {
            List<Csv.Row> all = Csv.parse(files.getOrDefault(file, ""));
            List<Csv.Row> rows = new ArrayList<>();
            int columns = HEADERS.get(file).size();
            for (int i = 1; i < all.size(); i++) {
                Csv.Row row = all.get(i);
                if (row.fields().size() != columns) {
                    reject(file, row, "expected " + columns + " columns, found " + row.fields().size());
                } else {
                    rows.add(row);
                }
            }
            return rows;
        }

        private void reject(String file, Csv.Row row, String reason) {
            rejected.add(new Rejected(file, row.lineNumber(), reason, row.raw()));
        }

        void semesters() {
            for (Csv.Row row : rows(SEMESTERS)) {
                List<String> f = row.fields();
                try {
                    if (semesters.containsKey(f.get(0))) {
                        throw new IllegalArgumentException("duplicate semester " + f.get(0));
                    }
                    Semester semester = new Semester(f.get(0), optionalDate(f.get(1)), optionalDate(f.get(2)));
                    semesters.put(f.get(0), semester);
                    store.getSemesters().add(semester);
                } catch (RuntimeException e) {
                    reject(SEMESTERS, row, e.getMessage());
                }
            }
        }

        void classrooms() {
            for (Csv.Row row : rows(CLASSROOMS)) {
                List<String> f = row.fields();
                try {
                    manager.createClassroom(f.get(0), Integer.parseInt(f.get(2)), f.get(1));
                } catch (RuntimeException e) {
                    reject(CLASSROOMS, row, e.getMessage());
                }
            }
        }

        // Prerequisites may point to any course in the file, so rows are checked as a whole first:
        // a row whose prerequisite is missing or part of a cycle is rejected, then courses are created in
        // prerequisite order.
        void courses() {
            Map<String, Csv.Row> byCode = new LinkedHashMap<>();
            Map<String, List<String>> prerequisitesOf = new HashMap<>();
            for (Csv.Row row : rows(COURSES)) {
                List<String> f = row.fields();
                try {
                    Integer.parseInt(f.get(2));
                    Integer.parseInt(f.get(3));
                    if (byCode.containsKey(f.get(0))) {
                        throw new IllegalArgumentException("duplicate course code " + f.get(0));
                    }
                    byCode.put(f.get(0), row);
                    prerequisitesOf.put(f.get(0), split(f.get(4)));
                } catch (RuntimeException e) {
                    reject(COURSES, row, e.getMessage());
                }
            }

            // Kahn's algorithm: a course is ready once all its prerequisites are ready.
            Map<String, Integer> missing = new HashMap<>();
            Map<String, List<String>> dependents = new HashMap<>();
            Deque<String> ready = new ArrayDeque<>();
            for (String code : byCode.keySet()) {
                int count = 0;
                for (String prerequisite : prerequisitesOf.get(code)) {
                    if (byCode.containsKey(prerequisite)) {
                        count++;
                        dependents.computeIfAbsent(prerequisite, k -> new ArrayList<>()).add(code);
                    } else {
                        count = -1;
                        break;
                    }
                }
                if (count == -1) {
                    continue;
                }
                missing.put(code, count);
                if (count == 0) {
                    ready.add(code);
                }
            }
            Map<String, Course> created = new HashMap<>();
            Set<String> failed = new HashSet<>();
            while (!ready.isEmpty()) {
                String code = ready.poll();
                Csv.Row row = byCode.get(code);
                List<String> f = row.fields();
                try {
                    Course course = manager.createCourse(code, f.get(1), Integer.parseInt(f.get(2)),
                            Integer.parseInt(f.get(3)));
                    List<Course> prerequisites = new ArrayList<>();
                    for (String prerequisite : prerequisitesOf.get(code)) {
                        prerequisites.add(created.get(prerequisite));
                    }
                    course.setPrerequisites(prerequisites);
                    created.put(code, course);
                } catch (RuntimeException e) {
                    reject(COURSES, row, e.getMessage());
                    failed.add(code);
                    continue;
                }
                for (String dependent : dependents.getOrDefault(code, List.of())) {
                    if (missing.merge(dependent, -1, Integer::sum) == 0) {
                        ready.add(dependent);
                    }
                }
            }
            for (Map.Entry<String, Csv.Row> entry : byCode.entrySet()) {
                if (!created.containsKey(entry.getKey()) && !failed.contains(entry.getKey())) {
                    reject(COURSES, entry.getValue(), "missing, rejected or cyclic prerequisite");
                }
            }
        }

        void sections() {
            for (Csv.Row row : rows(SECTIONS)) {
                List<String> f = row.fields();
                try {
                    Course course = findCourse(f.get(1));
                    Semester semester = semesters.get(f.get(2));
                    if (semester == null) {
                        throw new IllegalArgumentException("unknown semester " + f.get(2));
                    }
                    int quota = Integer.parseInt(f.get(4));
                    Classroom room = null;
                    if (!f.get(5).isEmpty() || !f.get(6).isEmpty()) {
                        room = findClassroom(f.get(5), f.get(6));
                    }
                    List<TimeSlot> slots = new ArrayList<>();
                    for (String slot : split(f.get(7))) {
                        slots.add(timeSlot(slot));
                    }
                    String instructor = f.get(3).isEmpty() ? null : f.get(3);
                    Section section = manager.createSection(f.get(0), course, semester, instructor, quota);
                    section.setTimeSlots(slots);
                    section.setClassroom(room);
                    sections.put(f.get(0), section);
                } catch (RuntimeException e) {
                    reject(SECTIONS, row, e.getMessage());
                }
            }
        }

        void students() {
            for (Csv.Row row : rows(STUDENTS)) {
                List<String> f = row.fields();
                try {
                    if (students.containsKey(f.get(0))) {
                        throw new IllegalArgumentException("duplicate student " + f.get(0));
                    }
                    Student student = new Student(f.get(0), f.get(1), f.get(2), f.get(3), Integer.parseInt(f.get(4)));
                    students.put(f.get(0), student);
                    store.getStudents().add(student);
                } catch (RuntimeException e) {
                    reject(STUDENTS, row, e.getMessage());
                }
            }
        }

        void staff() {
            for (Csv.Row row : rows(STAFF)) {
                List<String> f = row.fields();
                try {
                    if (!staffIds.add(f.get(0))) {
                        throw new IllegalArgumentException("duplicate staff " + f.get(0));
                    }
                    store.getStaffMembers().add(new Staff(f.get(0), f.get(1), f.get(2), f.get(3), f.get(4)));
                } catch (RuntimeException e) {
                    reject(STAFF, row, e.getMessage());
                }
            }
        }

        void enrollments() {
            for (Csv.Row row : rows(ENROLLMENTS)) {
                List<String> f = row.fields();
                try {
                    if (enrollmentIds.contains(f.get(0))) {
                        throw new IllegalArgumentException("duplicate enrollment " + f.get(0));
                    }
                    Student student = students.get(f.get(1));
                    if (student == null) {
                        throw new IllegalArgumentException("unknown student " + f.get(1));
                    }
                    Section section = sections.get(f.get(2));
                    if (section == null) {
                        throw new IllegalArgumentException("unknown section " + f.get(2));
                    }
                    Enrollment enrollment = new Enrollment(f.get(0), student, section,
                            LocalDateTime.parse(f.get(3)), EnrollmentStatus.valueOf(f.get(4)));
                    enrollmentIds.add(f.get(0));
                    student.getCurrentEnrollments().add(enrollment);
                    store.getEnrollments().add(enrollment);
                } catch (RuntimeException e) {
                    reject(ENROLLMENTS, row, e.getMessage());
                }
            }
        }

        void transcripts() {
            for (Csv.Row row : rows(TRANSCRIPTS)) {
                List<String> f = row.fields();
                try {
                    Student student = students.get(f.get(0));
                    if (student == null) {
                        throw new IllegalArgumentException("unknown student " + f.get(0));
                    }
                    student.getTranscript().addCourseGrade(findCourse(f.get(1)), LetterGrade.valueOf(f.get(2)));
                } catch (RuntimeException e) {
                    reject(TRANSCRIPTS, row, e.getMessage());
                }
            }
        }

        // enrolledCount is not saved: it is the number of ACTIVE enrollments.
        void countActiveEnrollments() {
            Map<Section, Integer> counts = new IdentityHashMap<>();
            for (Enrollment e : store.getEnrollments()) {
                if (e.getStatus() == EnrollmentStatus.ACTIVE) {
                    counts.merge(e.getSection(), 1, Integer::sum);
                }
            }
            for (Section s : store.getSections()) {
                s.setEnrolledCount(counts.getOrDefault(s, 0));
            }
        }

        private Course findCourse(String code) {
            for (Course c : store.getCourses()) {
                if (c.getCourseCode().equals(code)) {
                    return c;
                }
            }
            throw new IllegalArgumentException("unknown course " + code);
        }

        private Classroom findClassroom(String roomId, String building) {
            for (Classroom c : store.getClassrooms()) {
                if (c.getRoomId().equals(roomId) && c.getBuilding().equals(building)) {
                    return c;
                }
            }
            throw new IllegalArgumentException("unknown classroom " + roomId + " " + building);
        }
    }

    // "MON 09:00-11:00"
    private static TimeSlot timeSlot(String text) {
        String[] dayAndTimes = text.trim().split(" ");
        String[] times = dayAndTimes.length == 2 ? dayAndTimes[1].split("-") : new String[0];
        if (times.length != 2) {
            throw new IllegalArgumentException("bad time slot " + text);
        }
        return new TimeSlot(DayOfWeek.valueOf(dayAndTimes[0]), LocalTime.parse(times[0]), LocalTime.parse(times[1]));
    }

    private static List<String> split(String text) {
        List<String> parts = new ArrayList<>();
        for (String part : text.split(";")) {
            if (!part.isBlank()) {
                parts.add(part.trim());
            }
        }
        return parts;
    }

    private static LocalDate optionalDate(String text) {
        return text.isEmpty() ? null : LocalDate.parse(text);
    }
}
