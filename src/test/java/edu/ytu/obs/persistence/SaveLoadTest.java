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
import edu.ytu.obs.service.PasswordHasher;
import edu.ytu.obs.service.SectionManager;
import edu.ytu.obs.service.TimetableConflictChecker;
import java.nio.charset.Charset;
import java.util.ArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — saveAll/loadAll tests selected by Berrak Başak; 21.12.2026: first-run test also checks seeded courses, classrooms, sections, prerequisites and completed courses
// AI: Claude Code (Sonnet 5.6) — reviewed by Berrak Başak, 22.12.2026 — saving after rejected rows is refused; tests for damaged or hand-edited files
class SaveLoadTest {

    private static final LocalDateTime ENROLLED_AT = LocalDateTime.of(2026, 12, 1, 10, 30);

    @TempDir
    Path tempDir;

    private final FilePersistenceManager files = FilePersistenceManager.getInstance();
    private Path dir;
    private DataStore store;
    private SectionManager manager;
    private Course math;
    private Course oop;
    private Semester fall;
    private Classroom d101;
    private Section sectionA;
    private Student ali;

    private final CountDownLatch release = new CountDownLatch(1);

    @BeforeEach
    void setUp() {
        dir = tempDir.resolve("data");
        store = new DataStore();
        manager = new SectionManager(store, new TimetableConflictChecker());
        math = manager.createCourse("MAT1071", "Calculus", 5, 1);
        oop = manager.createCourse("BLM2012", "Object Oriented Programming", 4, 2);
        oop.addPrerequisite(math);
        fall = new Semester("2026-2027 Fall", LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30));
        store.getSemesters().add(fall);
        d101 = manager.createClassroom("D101", 60, "EEF");

        sectionA = manager.createSection("A", oop, fall, "Ayse Hoca", 30);
        Section slots = new Section("A", oop, fall, "Ayse Hoca", 30);
        slots.setTimeSlots(List.of(new TimeSlot(DayOfWeek.MON, LocalTime.of(9, 0), LocalTime.of(11, 0)),
                new TimeSlot(DayOfWeek.WED, LocalTime.of(13, 0), LocalTime.of(14, 0))));
        manager.updateSection(slots);
        manager.assignClassroom(sectionA, d101);

        ali = new Student("22011001", "Ali", "Veli", PasswordHasher.hash("secret"), 2);
        store.getStudents().add(ali);
        ali.getTranscript().addCourseGrade(math, LetterGrade.BB);
        store.getStaffMembers().add(new Staff("admin", "Admin", "User", PasswordHasher.hash("1234"), "Student Affairs"));
        enroll("E1", ali, sectionA, EnrollmentStatus.ACTIVE);
    }

    @AfterEach
    void releaseSave() {
        release.countDown();
    }

    private Enrollment enroll(String id, Student student, Section section, EnrollmentStatus status) {
        Enrollment enrollment = new Enrollment(id, student, section, ENROLLED_AT, status);
        student.getCurrentEnrollments().add(enrollment);
        store.getEnrollments().add(enrollment);
        if (status == EnrollmentStatus.ACTIVE) {
            section.setEnrolledCount(section.getEnrolledCount() + 1);
        }
        return enrollment;
    }

    private DataStore saveAndLoad() {
        files.saveAll(store, dir);
        DataStore loaded = new DataStore();
        LoadResult result = files.loadAll(loaded, dir);
        assertEquals(0, result.rejectedRows());
        assertFalse(result.initialDataCreated());
        return loaded;
    }

    private static Section section(DataStore store, String id) {
        return store.getSections().stream().filter(s -> s.getSectionId().equals(id)).findFirst().orElseThrow();
    }

    private static Course course(DataStore store, String code) {
        return store.getCourses().stream().filter(c -> c.getCourseCode().equals(code)).findFirst().orElseThrow();
    }

    private void append(String file, String line) throws Exception {
        Files.writeString(dir.resolve(file), line + "\r\n", StandardCharsets.UTF_8, StandardOpenOption.APPEND);
    }

    @Test
    void saveThenLoad_restoresEveryObject() {
        DataStore loaded = saveAndLoad();

        Course loadedOop = course(loaded, "BLM2012");
        assertEquals("Object Oriented Programming", loadedOop.getTitle());
        assertEquals(4, loadedOop.getCredits());
        assertEquals(2, loadedOop.getTargetYear());
        assertEquals(List.of("MAT1071"), loadedOop.getPrerequisites().stream().map(Course::getCourseCode).toList());

        Semester loadedFall = loaded.getSemesters().get(0);
        assertEquals("2026-2027 Fall", loadedFall.getName());
        assertEquals(LocalDate.of(2026, 9, 1), loadedFall.getRegistrationStart());
        assertEquals(LocalDate.of(2026, 9, 30), loadedFall.getRegistrationEnd());

        Classroom room = loaded.getClassrooms().get(0);
        assertEquals("D101", room.getRoomId());
        assertEquals("EEF", room.getBuilding());
        assertEquals(60, room.getCapacity());

        Section a = section(loaded, "A");
        assertEquals("Ayse Hoca", a.getInstructorName());
        assertEquals(30, a.getQuota());
        assertEquals(sectionA.getTimeSlots(), a.getTimeSlots());
        assertEquals("D101", a.getClassroom().getRoomId());

        Student student = loaded.getStudents().get(0);
        assertEquals("22011001", student.getStudentId());
        assertEquals("Ali", student.getName());
        assertEquals("Veli", student.getSurname());
        assertEquals(2, student.getYear());
        assertTrue(PasswordHasher.matches("secret", student.getPassword()));
        assertEquals(LetterGrade.BB, student.getTranscript().getLatestGradesByCourse().get(course(loaded, "MAT1071")));

        Staff staff = loaded.getStaffMembers().get(0);
        assertEquals("admin", staff.getId());
        assertEquals("Student Affairs", staff.getTitle());

        Enrollment enrollment = loaded.getEnrollments().get(0);
        assertEquals("E1", enrollment.getEnrollmentId());
        assertEquals(EnrollmentStatus.ACTIVE, enrollment.getStatus());
        assertEquals(ENROLLED_AT, enrollment.getDateOfEnrollment());
    }

    @Test
    void enrolledCount_isCountedFromActiveEnrollments() {
        Student veli = new Student("22011002", "Veli", "Ali", PasswordHasher.hash("x"), 2);
        store.getStudents().add(veli);
        enroll("E2", veli, sectionA, EnrollmentStatus.DROPPED);
        sectionA.setEnrolledCount(99);

        DataStore loaded = saveAndLoad();

        assertEquals(1, section(loaded, "A").getEnrolledCount());
        assertEquals(2, loaded.getEnrollments().size());
    }

    @Test
    void loadedLinks_pointToTheRegisteredObjects() {
        DataStore loaded = saveAndLoad();

        Section a = section(loaded, "A");
        Enrollment enrollment = loaded.getEnrollments().get(0);
        assertSame(course(loaded, "BLM2012"), a.getCourse());
        assertSame(course(loaded, "MAT1071"), course(loaded, "BLM2012").getPrerequisites().get(0));
        assertSame(loaded.getClassrooms().get(0), a.getClassroom());
        assertSame(loaded.getSemesters().get(0), a.getSemester());
        assertSame(a, enrollment.getSection());
        assertSame(loaded.getStudents().get(0), enrollment.getStudent());
        assertSame(enrollment, loaded.getStudents().get(0).getCurrentEnrollments().get(0));
    }

    @Test
    void deletedSection_enrollmentsAreNotSaved_evenIfTheIdIsReused() {
        manager.deleteSection("A");
        manager.createSection("A", oop, fall, "New Hoca", 20);

        DataStore loaded = saveAndLoad();

        assertEquals("New Hoca", section(loaded, "A").getInstructorName());
        assertTrue(loaded.getEnrollments().isEmpty());
        assertTrue(loaded.getStudents().get(0).getCurrentEnrollments().isEmpty());
        assertEquals(0, section(loaded, "A").getEnrolledCount());
    }

    @Test
    void fieldWithCommaQuoteAndLineBreak_survivesSaveAndLoad() {
        String title = "Programming, \"Lab\"\nPart 2";
        manager.createCourse("BLM2013", title, 2, 2);

        DataStore loaded = saveAndLoad();

        assertEquals(title, course(loaded, "BLM2013").getTitle());
    }

    @Test
    void brokenRow_isRejected_withRowsThatDependOnIt() throws Exception {
        files.saveAll(store, dir);
        append(DataFiles.SECTIONS, "B,NO1000,2026-2027 Fall,X,10,,,");
        append(DataFiles.ENROLLMENTS, "E9,22011001,B,2026-12-01T10:30,ACTIVE");

        DataStore loaded = new DataStore();
        LoadResult result = files.loadAll(loaded, dir);

        assertEquals(2, result.rejectedRows());
        assertEquals(1, loaded.getSections().size());
        assertEquals(1, loaded.getEnrollments().size());
        List<String> rejectedLines = Files.readAllLines(dir.resolve(FilePersistenceManager.REJECTED));
        assertEquals(3, rejectedLines.size());
        assertTrue(rejectedLines.get(1).contains("unknown course NO1000"));
        assertTrue(rejectedLines.get(2).contains("unknown section B"));

        // saving is off after rejected rows, so the files and rejected.csv stay
        assertThrows(IllegalStateException.class, () -> files.saveAll(loaded, dir));
        assertTrue(Files.exists(dir.resolve(FilePersistenceManager.REJECTED)));
    }

    @Test
    void unfinishedTemporaryFolder_isIgnored() throws Exception {
        files.saveAll(store, dir);
        Path tmp = tempDir.resolve("data.tmp");
        Files.createDirectories(tmp);
        Files.writeString(tmp.resolve(DataFiles.SECTIONS), "garbage");

        DataStore loaded = new DataStore();
        assertEquals(0, files.loadAll(loaded, dir).rejectedRows());

        assertEquals(1, loaded.getSections().size());
        assertFalse(Files.exists(tmp));
    }

    @Test
    void missingDataFolder_isRecoveredFromTheOldFolder() throws Exception {
        files.saveAll(store, dir);
        // a crash right after "data -> data.old", before "data.tmp -> data"
        Files.move(dir, tempDir.resolve("data.old"));
        Files.createDirectories(tempDir.resolve("data.tmp"));

        DataStore loaded = new DataStore();
        LoadResult result = files.loadAll(loaded, dir);

        assertFalse(result.initialDataCreated());
        assertEquals("A", loaded.getSections().get(0).getSectionId());
        assertTrue(Files.exists(dir));
        assertFalse(Files.exists(tempDir.resolve("data.old")));
    }

    @Test
    void noDataFolder_createsInitialDataAndSavesIt() {
        DataStore first = new DataStore();
        LoadResult result = files.loadAll(first, dir);

        assertTrue(result.initialDataCreated());
        assertEquals(1, first.getStaffMembers().size());
        assertEquals(4, first.getStudents().size());
        for (Student s : first.getStudents()) {
            assertTrue(PasswordHasher.matches(InitialData.INITIAL_PASSWORD, s.getPassword()));
        }
        assertTrue(PasswordHasher.matches(InitialData.INITIAL_PASSWORD, first.getStaffMembers().get(0).getPassword()));
        assertTrue(first.getSemesters().get(0).isRegistrationOpen());
        assertTrue(Files.exists(dir.resolve(DataFiles.STUDENTS)));

        DataStore second = new DataStore();
        LoadResult again = files.loadAll(second, dir);
        assertFalse(again.initialDataCreated());
        assertEquals(4, second.getStudents().size());
        assertEquals(10, second.getCourses().size());
        assertEquals(3, second.getClassrooms().size());
        assertEquals(11, second.getSections().size());
        Course organization = second.getCourses().stream()
                .filter(c -> c.getCourseCode().equals("BLM2022")).findFirst().orElseThrow();
        assertEquals(1, organization.getPrerequisites().size());
        assertEquals("BLM2611", organization.getPrerequisites().get(0).getCourseCode());
        Student mehmet = second.getStudents().stream()
                .filter(s -> s.getStudentId().equals("25011002")).findFirst().orElseThrow();
        assertTrue(mehmet.hasPassedCourse(organization.getPrerequisites().get(0)));
        assertEquals(first.getSemesters().get(0).getRegistrationStart(),
                second.getSemesters().get(0).getRegistrationStart());
    }

    @Test
    void secondSave_waitsForTheFirst() throws Exception {
        CountDownLatch snapshotTaken = new CountDownLatch(1);
        CompletableFuture<Void> first = CompletableFuture.runAsync(() -> files.save(store, dir, () -> {
            snapshotTaken.countDown();
            try {
                release.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }));
        assertTrue(snapshotTaken.await(5, TimeUnit.SECONDS));

        CompletableFuture<Void> second = CompletableFuture.runAsync(() -> files.saveAll(store, dir));
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!files.hasQueuedSave() && System.nanoTime() < deadline) {
            Thread.onSpinWait();
        }
        assertTrue(files.hasQueuedSave());
        assertFalse(second.isDone());

        release.countDown();
        first.get(5, TimeUnit.SECONDS);
        second.get(5, TimeUnit.SECONDS);
        DataStore loaded = new DataStore();
        assertEquals(0, files.loadAll(loaded, dir).rejectedRows());
        assertEquals(1, loaded.getSections().size());
        assertEquals("D101", loaded.getSections().get(0).getClassroom().getRoomId());
    }

    private List<String> lines(String file) throws Exception {
        return new ArrayList<>(Files.readAllLines(dir.resolve(file), StandardCharsets.UTF_8));
    }

    // A first run writes the demo data, which the tests below then damage.
    private void createInitialData() {
        files.loadAll(new DataStore(), dir);
    }

    // After a rejected row, the next save rewrote the files without it, losing it for good.
    @Test
    void save_afterRejectedRows_isRefusedAndFilesStayAsTheyAre() throws Exception {
        createInitialData();
        append("courses.csv", "BROKEN");
        String before = Files.readString(dir.resolve("courses.csv"));
        DataStore store = new DataStore();

        assertEquals(1, files.loadAll(store, dir).rejectedRows());

        assertThrows(IllegalStateException.class, () -> files.saveAll(store, dir));
        assertEquals(before, Files.readString(dir.resolve("courses.csv")));
    }

    // Once the file is repaired and loads cleanly, saving must work again.
    @Test
    void save_afterRepairedFileLoadsCleanly_worksAgain() throws Exception {
        createInitialData();
        String good = Files.readString(dir.resolve("courses.csv"));
        append("courses.csv", "BROKEN");
        files.loadAll(new DataStore(), dir);
        Files.writeString(dir.resolve("courses.csv"), good);

        DataStore store = new DataStore();
        files.loadAll(store, dir);
        files.saveAll(store, dir);
    }

    // An ANSI file stopped the start with a message that did not say which file or why.
    @Test
    void load_nonUtf8File_namesTheFileAndTheFix() throws Exception {
        createInitialData();
        Files.write(dir.resolve("students.csv"), "studentId,name\r\n1,Ayşe\r\n".getBytes(Charset.forName("windows-1254")));

        RuntimeException e = assertThrows(RuntimeException.class, () -> files.loadAll(new DataStore(), dir));

        assertTrue(e.getMessage().contains("students.csv"), e.getMessage());
        assertTrue(e.getMessage().contains("UTF-8"), e.getMessage());
    }

    // A deleted header made the first data row disappear without any report.
    @Test
    void load_missingHeader_rejectsTheWholeFile() throws Exception {
        createInitialData();
        List<String> rows = lines("courses.csv");
        rows.remove(0);
        Files.write(dir.resolve("courses.csv"), rows);

        DataStore store = new DataStore();
        LoadResult result = files.loadAll(store, dir);

        assertTrue(store.getCourses().isEmpty());
        assertTrue(result.rejectedRows() > 0);
        assertTrue(Files.readString(dir.resolve("rejected.csv")).contains("unexpected header"));
    }

    // Without staff.csv nobody could sign in as staff.
    @Test
    void load_missingStaffFile_addsTheDefaultAdmin() throws Exception {
        createInitialData();
        Files.delete(dir.resolve("staff.csv"));

        DataStore store = new DataStore();
        files.loadAll(store, dir);

        assertEquals("admin", store.getStaffMembers().get(0).getId());
    }

    // A hand-edited file could load the same student twice into a section.
    @Test
    void load_duplicateActiveEnrollment_isRejected() throws Exception {
        createInitialData();
        append("enrollments.csv", "E1,26011001,BLM2012-01,2026-12-01T10:00,ACTIVE");
        append("enrollments.csv", "E2,26011001,BLM2012-01,2026-12-01T10:00,ACTIVE");

        DataStore store = new DataStore();
        assertEquals(1, files.loadAll(store, dir).rejectedRows());
        assertEquals(1, store.getEnrollments().size());
    }

    // More ACTIVE enrollments than the quota were loaded (BLM2521-01 has quota 2).
    @Test
    void load_enrollmentsBeyondQuota_areRejected() throws Exception {
        createInitialData();
        append("enrollments.csv", "E1,26011001,BLM2521-01,2026-12-01T10:00,ACTIVE");
        append("enrollments.csv", "E2,25011002,BLM2521-01,2026-12-01T10:00,ACTIVE");
        append("enrollments.csv", "E3,24011003,BLM2521-01,2026-12-01T10:00,ACTIVE");
        append("enrollments.csv", "E4,23011004,BLM2521-01,2026-12-01T10:00,DROPPED");

        DataStore store = new DataStore();
        assertEquals(1, files.loadAll(store, dir).rejectedRows());
        assertEquals(2, store.getEnrollments().stream()
                .filter(e -> e.getStatus() == EnrollmentStatus.ACTIVE).count());
        assertTrue(store.getEnrollments().stream().map(Enrollment::getEnrollmentId).anyMatch("E4"::equals));
    }

    // A quota larger than the classroom was accepted.
    @Test
    void load_quotaAboveClassroomCapacity_isRejected() throws Exception {
        createInitialData();
        append("sections.csv", "BIG-01,BLM2012,2026-2027 Fall,X,999,111,EEF-D,FRI 09:00-10:00");

        DataStore store = new DataStore();
        assertEquals(1, files.loadAll(store, dir).rejectedRows());
        assertTrue(store.getSections().stream().noneMatch(s -> s.getSectionId().equals("BIG-01")));
    }

    // A trailing space or a different letter case in a key made the row be rejected.
    @Test
    void load_keysWithSpacesOrOtherCase_stillMatch() throws Exception {
        createInitialData();
        append("sections.csv", "NEW-01 ,blm2012 ,2026-2027 Fall,X,10,111 ,eef-d,FRI 09:00-10:00");
        append("enrollments.csv", "E1,26011001,new-01,2026-12-01T10:00,ACTIVE");

        DataStore store = new DataStore();
        assertEquals(0, files.loadAll(store, dir).rejectedRows());
    }

    // AI: Claude Code (Opus 5.6) — reviewed by Berrak Başak, 22.12.2026 — Added the tests below
    // A lost or emptied file loaded as "no rows", and the next save made the loss permanent.
    @Test
    void load_missingOrEmptyFile_isReportedAndSavingIsRefused() throws Exception {
        for (String file : DataFiles.HEADERS.keySet()) {
            for (boolean delete : new boolean[]{true, false}) {
                files.saveAll(store, dir);
                String good = Files.readString(dir.resolve(file));
                if (delete) {
                    Files.delete(dir.resolve(file));
                } else {
                    Files.write(dir.resolve(file), new byte[0]);
                }

                DataStore loaded = new DataStore();
                assertTrue(files.loadAll(loaded, dir).rejectedRows() > 0, file);
                assertThrows(IllegalStateException.class, () -> files.saveAll(loaded, dir), file);

                Files.writeString(dir.resolve(file), good);
                assertEquals(0, files.loadAll(new DataStore(), dir).rejectedRows(), file);
            }
        }
    }

    @Test
    void load_missingStaffFile_saysThatTheDefaultAdminWasAdded() throws Exception {
        createInitialData();
        assertFalse(files.loadAll(new DataStore(), dir).defaultAdminAdded());
        Files.delete(dir.resolve("staff.csv"));

        assertTrue(files.loadAll(new DataStore(), dir).defaultAdminAdded());
    }

    @Test
    void load_emptyFolderMadeByHand_getsTheInitialData() throws Exception {
        Files.createDirectories(dir);

        DataStore first = new DataStore();

        assertTrue(files.loadAll(first, dir).initialDataCreated());
        assertEquals(1, first.getSemesters().size());
    }

    // The old folder could not be deleted, so every later save and the next start failed.
    @Test
    void save_withReadOnlyFile_succeedsAndLaterSavesWork() throws Exception {
        files.saveAll(store, dir);
        assertTrue(dir.resolve(DataFiles.STAFF).toFile().setReadOnly());
        ali.setName("Changed");

        files.saveAll(store, dir);
        files.saveAll(store, dir);

        DataStore loaded = new DataStore();
        assertEquals(0, files.loadAll(loaded, dir).rejectedRows());
        assertEquals("Changed", loaded.getStudents().get(0).getName());
        assertFalse(Files.exists(tempDir.resolve("data.old")));
    }

    @Test
    void save_keepsOtherFilesAndFoldersInTheDataFolder() throws Exception {
        files.saveAll(store, dir);
        Files.writeString(dir.resolve("backup.txt"), "mine");
        Files.createDirectories(dir.resolve("notes"));
        Files.writeString(dir.resolve("notes").resolve("a.txt"), "note");

        files.saveAll(store, dir);

        assertEquals("mine", Files.readString(dir.resolve("backup.txt")));
        assertEquals("note", Files.readString(dir.resolve("notes").resolve("a.txt")));
    }

    @Test
    void lockDataFolder_secondUse_isRefusedUntilTheFirstEnds() {
        assertTrue(files.lockDataFolder(dir));
        try {
            assertFalse(files.lockDataFolder(dir));
        } finally {
            files.unlockDataFolder();
        }
        assertTrue(files.lockDataFolder(dir));
        files.unlockDataFolder();
    }

    @Test
    void rejectedList_doesNotGrowWithEveryStart() throws Exception {
        createInitialData();
        append("courses.csv", "BROKEN");
        files.loadAll(new DataStore(), dir);
        files.loadAll(new DataStore(), dir);

        assertEquals(2, lines(FilePersistenceManager.REJECTED).size());
    }

    @Test
    void load_blankOrReversedSemester_isRejected_andSemesterNameIgnoresCase() throws Exception {
        createInitialData();
        append("semesters.csv", ",,");
        append("semesters.csv", "2027 Spring,2027-05-01,2027-01-01");
        append("sections.csv", "NEW-01,BLM2012,2026-2027 FALL ,X,10,,,");

        DataStore loaded = new DataStore();
        assertEquals(2, files.loadAll(loaded, dir).rejectedRows());
        assertEquals("NEW-01", section(loaded, "NEW-01").getSectionId());
    }

    @Test
    void load_sectionWithOverlappingTimeSlots_isRejectedAndNotHalfLoaded() throws Exception {
        createInitialData();
        append("sections.csv", "BAD-01,BLM2012,2026-2027 Fall,X,10,,,MON 09:00-11:00;MON 10:00-12:00");

        DataStore loaded = new DataStore();
        assertEquals(1, files.loadAll(loaded, dir).rejectedRows());
        assertTrue(loaded.getSections().stream().noneMatch(s -> s.getSectionId().equals("BAD-01")));
    }

    // AI: Claude Code (Opus 5.6) — reviewed by Berrak Başak, 22.12.2026 — Added this test
    @Test
    void load_staffWithBlankId_isRejected() throws Exception {
        createInitialData();
        append("staff.csv", " ,Ali,Veli,hash,Officer");

        DataStore loaded = new DataStore();
        assertEquals(1, files.loadAll(loaded, dir).rejectedRows());
        assertEquals(1, loaded.getStaffMembers().size());
        assertThrows(IllegalArgumentException.class, () -> loaded.getStaffMembers().get(0).setId(null));
    }
}
