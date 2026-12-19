package edu.ytu.obs.gui;

import edu.ytu.obs.model.Classroom;
import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.DayOfWeek;
import edu.ytu.obs.model.Enrollment;
import edu.ytu.obs.model.EnrollmentStatus;
import edu.ytu.obs.model.LetterGrade;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.Student;
import edu.ytu.obs.model.TimeSlot;
import edu.ytu.obs.persistence.DataStore;
import edu.ytu.obs.service.EnrollmentManager;
import edu.ytu.obs.service.PrerequisiteChecker;
import edu.ytu.obs.service.TimetableConflictChecker;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.time.LocalDate;
import java.time.LocalTime;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 19.12.2026 — One-click IntelliJ preview launcher for Kisi 1 GUI screens without touching ObsApp
public class Kisi1PreviewApp {

    public static void main(String[] args) {
        Application.launch(PreviewFxApp.class, args);
    }

    public static class PreviewFxApp extends Application {
        @Override
        public void start(Stage stage) {
            DataStore store = new DataStore();
            Semester fall = new Semester("2026-2027 Fall", LocalDate.now().minusDays(5), LocalDate.now().plusDays(15));
            store.getSemesters().add(fall);

            Classroom d101 = new Classroom("101", 60, "EEF");
            Classroom d204 = new Classroom("204", 40, "EEF");
            store.getClassrooms().add(d101);
            store.getClassrooms().add(d204);

            Course introCs = new Course("BLM1011", "Bilgisayar Bilimlerine Giriş", 4, 1);
            Course oop = new Course("BLM2012", "Nesneye Yönelik Programlama", 4, 2);
            oop.addPrerequisite(introCs);
            Course dataStruct = new Course("BLM2021", "Veri Yapıları", 4, 2);
            dataStruct.addPrerequisite(introCs);
            Course os = new Course("BLM3011", "İşletim Sistemleri", 4, 3);
            os.addPrerequisite(oop); // Student hasn't passed OOP yet -> tests prerequisite Alert popup
            Course ai = new Course("BLM3510", "Yapay Zeka", 3, 3);

            store.getCourses().add(introCs);
            store.getCourses().add(oop);
            store.getCourses().add(dataStruct);
            store.getCourses().add(os);
            store.getCourses().add(ai);

            Section secOop = new Section("BLM2012-1", oop, fall, "Doç. Dr. Yıldız", 60);
            secOop.setClassroom(d101);
            secOop.addTimeSlot(new TimeSlot(DayOfWeek.MON, LocalTime.of(9, 0), LocalTime.of(12, 0)));

            Section secDs1 = new Section("BLM2021-1", dataStruct, fall, "Prof. Dr. Kaya", 35);
            secDs1.setClassroom(d204);
            secDs1.addTimeSlot(new TimeSlot(DayOfWeek.WED, LocalTime.of(13, 0), LocalTime.of(16, 0)));

            // Overlaps with BLM2012-1 on Monday 10:00-12:00
            Section secAi = new Section("BLM3510-1", ai, fall, "Dr. Arslan", 30);
            secAi.setClassroom(d204);
            secAi.addTimeSlot(new TimeSlot(DayOfWeek.MON, LocalTime.of(10, 0), LocalTime.of(12, 0)));

            // Full section (quota 1, already 1 enrolled) -> tests QuotaExceededException Alert popup
            Section secFull = new Section("BLM2021-2", dataStruct, fall, "Dr. Demir", 1);
            secFull.setClassroom(d204);
            secFull.setEnrolledCount(1);
            secFull.addTimeSlot(new TimeSlot(DayOfWeek.FRI, LocalTime.of(14, 0), LocalTime.of(17, 0)));

            Section secOs = new Section("BLM3011-1", os, fall, "Prof. Dr. Korkmaz", 40);
            secOs.setClassroom(d101);
            secOs.addTimeSlot(new TimeSlot(DayOfWeek.THU, LocalTime.of(9, 0), LocalTime.of(12, 0)));

            store.getSections().add(secOop);
            store.getSections().add(secDs1);
            store.getSections().add(secAi);
            store.getSections().add(secFull);
            store.getSections().add(secOs);

            Student deniz = new Student("22011001", "Deniz Arda", "Şanal", "1234", 2);
            deniz.getTranscript().addCourseGrade(introCs, LetterGrade.AA);
            store.getStudents().add(deniz);

            TimetableConflictChecker fallbackConflictChecker = new TimetableConflictChecker() {
                @Override
                public boolean hasStudentConflict(Student student, Section candidate) {
                    try {
                        return super.hasStudentConflict(student, candidate);
                    } catch (UnsupportedOperationException ex) {
                        for (Enrollment e : student.getCurrentEnrollments()) {
                            if (e.getStatus() == EnrollmentStatus.ACTIVE && e.getSection() != null) {
                                for (TimeSlot s1 : e.getSection().getTimeSlots()) {
                                    for (TimeSlot s2 : candidate.getTimeSlots()) {
                                        if (s1.overlapsWith(s2)) {
                                            return true;
                                        }
                                    }
                                }
                            }
                        }
                        return false;
                    }
                }
            };

            EnrollmentManager manager = new EnrollmentManager(store, new PrerequisiteChecker(), fallbackConflictChecker);
            manager.enroll(deniz, secOop);

            StudentPortalView portal = new StudentPortalView(deniz, store, manager);
            Scene scene = new Scene(portal, 1100, 700);
            stage.setTitle("YTÜ OBS — Kişi 1 Öğrenci & Simülasyon Ekranları Önizleme");
            stage.setScene(scene);
            stage.show();
        }
    }
}
