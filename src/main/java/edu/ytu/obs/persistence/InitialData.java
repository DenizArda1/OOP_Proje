package edu.ytu.obs.persistence;

import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.Staff;
import edu.ytu.obs.model.Student;
import edu.ytu.obs.service.PasswordHasher;

import java.time.LocalDate;

// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — first-run data: one staff account, four students and one semester
final class InitialData {
    // Every initial account starts with this password; it is listed in the report.
    static final String INITIAL_PASSWORD = "1234";
    static final String SEMESTER_NAME = "2026-2027 Fall";

    private InitialData() {
    }

    // Registration is open for 30 days around the first run; the dates are then saved and stay fixed.
    static void fill(DataStore store, LocalDate today) {
        store.getStaffMembers().add(new Staff("admin", "Admin", "User", hash(), "Student Affairs"));
        store.getStudents().add(new Student("26011001", "Ayse", "Demir", hash(), 1));
        store.getStudents().add(new Student("25011002", "Mehmet", "Kaya", hash(), 2));
        store.getStudents().add(new Student("24011003", "Zeynep", "Celik", hash(), 3));
        store.getStudents().add(new Student("23011004", "Can", "Ozturk", hash(), 4));
        store.getSemesters().add(new Semester(SEMESTER_NAME, today.minusDays(30), today.plusDays(30)));
    }

    private static String hash() {
        return PasswordHasher.hash(INITIAL_PASSWORD);
    }
}
