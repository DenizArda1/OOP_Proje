package edu.ytu.obs.persistence;

import edu.ytu.obs.model.Classroom;
import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.DayOfWeek;
import edu.ytu.obs.model.LetterGrade;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.Staff;
import edu.ytu.obs.model.Student;
import edu.ytu.obs.model.TimeSlot;
import edu.ytu.obs.service.PasswordHasher;

import java.time.LocalDate;
import java.time.LocalTime;

// AI: Claude Code (Sonnet 5.5, Opus 5.5) — reviewed by Berrak Başak, 21.12.2026 — first-run data: one staff account, four students, one semester, ten courses, three classrooms, eleven fixed sections and completed-course history for demos
// AI: Claude Code (Sonnet 5.6) — reviewed by Berrak Başak, 22.12.2026 — Corrected after review: the admin account can be added on its own
final class InitialData {
    // Every initial account starts with this password; it is listed in the report.
    static final String INITIAL_PASSWORD = "1234";
    static final String SEMESTER_NAME = "2026-2027 Fall";

    private InitialData() {
    }

    // Registration is open for 30 days around the first run; the dates are then saved and stay fixed.
    static void fill(DataStore store, LocalDate today) {
        addAdmin(store);
        Student ayse = new Student("26011001", "Ayse", "Demir", hash(), 1);
        Student mehmet = new Student("25011002", "Mehmet", "Kaya", hash(), 2);
        Student zeynep = new Student("24011003", "Zeynep", "Celik", hash(), 3);
        Student can = new Student("23011004", "Can", "Ozturk", hash(), 4);
        store.getStudents().add(ayse);
        store.getStudents().add(mehmet);
        store.getStudents().add(zeynep);
        store.getStudents().add(can);
        Semester fall = new Semester(SEMESTER_NAME, today.minusDays(30), today.plusDays(30));
        store.getSemesters().add(fall);

        // Codes, titles, credits, years and prerequisites follow the YTU Computer Engineering curriculum.
        Course introCs = course(store, "BLM1011", "Introduction to Computer Science", 4, 1);
        Course math1 = course(store, "MAT1071", "Mathematics 1", 4, 1);
        Course oop = course(store, "BLM2012", "Object Oriented Programming", 4, 2);
        Course logic = course(store, "BLM2611", "Logic Circuits", 4, 2);
        Course diffEq = course(store, "BLM2642", "Differential Equations for Computer Engineers", 3, 2);
        Course statistics = course(store, "BLM2011", "Statistics and Probability", 3, 2);
        Course discrete = course(store, "BLM2521", "Discrete Mathematics", 3, 2);
        Course organization = course(store, "BLM2022", "Computer Organization", 3, 2);
        Course signals = course(store, "BLM2041", "Signals and Systems for Computer Engineers", 3, 2);
        Course database = course(store, "BLM3041", "Database Management", 4, 3);
        organization.addPrerequisite(logic);
        signals.addPrerequisite(diffEq);

        Classroom room111 = new Classroom("111", 80, "EEF-D");
        Classroom room012 = new Classroom("012", 60, "EEF-D");
        Classroom roomB11 = new Classroom("B11", 40, "EEF-D");
        store.getClassrooms().add(room111);
        store.getClassrooms().add(room012);
        store.getClassrooms().add(roomB11);

        // Quota 60 in a room for 80: the section for the 200-thread simulation scenario.
        section(store, "BLM2012-01", oop, fall, "Dr. Hakan Yildiz", 60, room111,
                slot(DayOfWeek.MON, 9, 11), slot(DayOfWeek.WED, 9, 11));
        // Sections of one course get the same weekly hours (4 here), only the days and times differ.
        section(store, "BLM2012-02", oop, fall, "Dr. Selin Arslan", 40, roomB11,
                slot(DayOfWeek.TUE, 13, 15), slot(DayOfWeek.THU, 13, 15));
        // Same time as BLM2642-01 in another room: a student taking both sees a timetable conflict.
        section(store, "BLM2611-01", logic, fall, "Prof. Mustafa Eren", 50, room012,
                slot(DayOfWeek.TUE, 9, 11));
        section(store, "BLM2642-01", diffEq, fall, "Dr. Elif Kaplan", 45, room111,
                slot(DayOfWeek.TUE, 9, 11));
        // Starts when BLM2012-01 ends on Wednesday: back to back, no conflict.
        section(store, "BLM2011-01", statistics, fall, "Dr. Burak Cetin", 50, room111,
                slot(DayOfWeek.WED, 11, 13));
        // Quota 2: becomes full after two enrollments.
        section(store, "BLM2521-01", discrete, fall, "Dr. Aylin Demirci", 2, roomB11,
                slot(DayOfWeek.MON, 13, 15));
        section(store, "BLM2022-01", organization, fall, "Prof. Kemal Aydin", 40, room012,
                slot(DayOfWeek.THU, 9, 12));
        section(store, "BLM2041-01", signals, fall, "Dr. Gokhan Tas", 40, roomB11,
                slot(DayOfWeek.FRI, 13, 16));

        // First-year and third-year sections, so students of different years have something to register for.
        section(store, "BLM1011-01", introCs, fall, "Dr. Ozlem Sahin", 50, room111,
                slot(DayOfWeek.MON, 13, 15), slot(DayOfWeek.THU, 9, 11));
        section(store, "MAT1071-01", math1, fall, "Prof. Cem Balci", 60, room012,
                slot(DayOfWeek.FRI, 9, 11));
        section(store, "BLM3041-01", database, fall, "Dr. Nur Ekinci", 40, room012,
                slot(DayOfWeek.WED, 14, 16));

        // Mehmet passed BLM2611, so he may take BLM2022 but not BLM2041.
        mehmet.getTranscript().addCourseGrade(logic, LetterGrade.BB);
        // Zeynep failed BLM2611 (BLM2022 stays blocked) but passed BLM2642 (BLM2041 is open).
        zeynep.getTranscript().addCourseGrade(logic, LetterGrade.FF);
        zeynep.getTranscript().addCourseGrade(diffEq, LetterGrade.CC);
        // Ayse and Can have no history: both BLM2022 and BLM2041 are rejected for them.
    }

    static void addAdmin(DataStore store) {
        store.getStaffMembers().add(new Staff("admin", "Admin", "User", hash(), "Student Affairs"));
    }

    private static Course course(DataStore store, String code, String title, int credits, int targetYear) {
        Course course = new Course(code, title, credits, targetYear);
        store.getCourses().add(course);
        return course;
    }

    private static void section(DataStore store, String id, Course course, Semester semester, String instructor,
                                int quota, Classroom room, TimeSlot... slots) {
        Section section = new Section(id, course, semester, instructor, quota);
        section.setClassroom(room);
        for (TimeSlot slot : slots) {
            section.addTimeSlot(slot);
        }
        store.getSections().add(section);
    }

    private static TimeSlot slot(DayOfWeek day, int startHour, int endHour) {
        return new TimeSlot(day, LocalTime.of(startHour, 0), LocalTime.of(endHour, 0));
    }

    private static String hash() {
        return PasswordHasher.hash(INITIAL_PASSWORD);
    }
}
