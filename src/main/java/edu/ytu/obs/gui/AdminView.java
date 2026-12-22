package edu.ytu.obs.gui;

import edu.ytu.obs.model.Classroom;
import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.Enrollment;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.Student;
import edu.ytu.obs.model.TimeSlot;
import edu.ytu.obs.persistence.DataStore;
import edu.ytu.obs.service.ReportGenerator;
import edu.ytu.obs.service.SectionManager;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — admin screen: courses, sections, classrooms, registration period and asynchronous report; UI texts translated to English
// AI: Claude Code (Sonnet 5.6) — reviewed by Berrak Başak, 22.12.2026 — Corrected after review: staff are told which students a time or credit change affects
// AI: Claude Code (Opus 5.6) — reviewed by Berrak Başak, 22.12.2026 — Added buttons to remove a prerequisite, remove a classroom and add a semester
// Every change goes through SectionManager; the screen never calls setters on registered objects.
public class AdminView extends TabPane {
    private final DataStore store;
    private final SectionManager manager;
    private final ReportGenerator reportGenerator;

    private final ObservableList<Course> courses = FXCollections.observableArrayList();
    private final ObservableList<Section> sections = FXCollections.observableArrayList();
    private final ObservableList<Classroom> classrooms = FXCollections.observableArrayList();
    private final ObservableList<Semester> semesters = FXCollections.observableArrayList();
    private final List<TableView<?>> tables = new ArrayList<>();
    private final Label registrationStatus = new Label();
    private ComboBox<Semester> registrationSemester;
    // Reports started and not finished yet; only changed on the GUI thread.
    private int pendingReports;

    public AdminView(DataStore store, SectionManager manager, ReportGenerator reportGenerator) {
        this.store = store;
        this.manager = manager;
        this.reportGenerator = reportGenerator;
        setTabClosingPolicy(TabClosingPolicy.UNAVAILABLE);
        getTabs().addAll(
                new Tab("Courses", coursesTab()),
                new Tab("Sections", sectionsTab()),
                new Tab("Classrooms", classroomsTab()),
                new Tab("Registration Period", registrationTab()),
                new Tab("Report", reportTab()));
        getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> refresh());
        refresh();
    }

    // ---------- courses ----------

    private Node coursesTab() {
        TableView<Course> table = table(courses);
        column(table, "Code", Course::getCourseCode);
        column(table, "Title", Course::getTitle);
        column(table, "Credits", c -> String.valueOf(c.getCredits()));
        column(table, "Year", c -> String.valueOf(c.getTargetYear()));
        column(table, "Prerequisites", c -> c.getPrerequisites().stream()
                .map(Course::getCourseCode).collect(Collectors.joining(", ")));

        TextField code = field("Code (BLM2012)");
        TextField title = field("Title");
        TextField credits = field("Credits");
        TextField year = field("Target year (1-4)");
        table.getSelectionModel().selectedItemProperty().addListener((obs, old, c) -> {
            if (c != null) {
                code.setText(c.getCourseCode());
                title.setText(c.getTitle());
                credits.setText(String.valueOf(c.getCredits()));
                year.setText(String.valueOf(c.getTargetYear()));
            }
        });
        ComboBox<Course> prerequisite = combo(courses, Course::getCourseCode, "Prerequisite");

        Button add = button("Add", () -> manager.createCourse(code.getText().trim(), title.getText().trim(),
                number(credits, "Credits"), number(year, "Target year")));
        Button update = button("Update selected", () -> {
            Course target = selected(table, "course");
            sameKey(code, target.getCourseCode(), "Course code");
            warnStudents("are now over the credit limit", manager.updateCourse(target, title.getText().trim(),
                    number(credits, "Credits"), number(year, "Target year")));
        });
        Button addPrerequisite = button("Add prerequisite to selected",
                () -> manager.addPrerequisite(selected(table, "course"), chosen(prerequisite, "prerequisite")));

        Button removePrerequisite = button("Remove prerequisite from selected",
                () -> manager.removePrerequisite(selected(table, "course"), chosen(prerequisite, "prerequisite")));

        return page(table, row(code, title, credits, year, add, update),
                row(prerequisite, addPrerequisite, removePrerequisite));
    }

    // ---------- sections ----------

    private Node sectionsTab() {
        TableView<Section> table = table(sections);
        column(table, "Section", Section::getSectionId);
        column(table, "Course", s -> s.getCourse().getCourseCode());
        column(table, "Semester", s -> s.getSemester().getName());
        column(table, "Instructor", s -> s.getInstructorName() == null ? "" : s.getInstructorName());
        column(table, "Enrolled / Quota", s -> s.getEnrolledCount() + " / " + s.getQuota());
        column(table, "Classroom", s -> roomText(s.getClassroom()));
        column(table, "Time slots", s -> slotsText(s.getTimeSlots()));

        TextField id = field("Section ID (BLM2012-1)");
        ComboBox<Course> course = combo(courses, Course::getCourseCode, "Course");
        ComboBox<Semester> semester = combo(semesters, Semester::getName, "Semester");
        TextField instructor = field("Instructor");
        TextField quota = field("Quota");
        TextField slots = field("Time slots: MON 09:00-11:00; WED 13:00-14:00");
        slots.setPrefColumnCount(28);
        table.getSelectionModel().selectedItemProperty().addListener((obs, old, s) -> {
            if (s != null) {
                id.setText(s.getSectionId());
                course.setValue(s.getCourse());
                semester.setValue(s.getSemester());
                instructor.setText(s.getInstructorName() == null ? "" : s.getInstructorName());
                quota.setText(String.valueOf(s.getQuota()));
                slots.setText(slotsText(s.getTimeSlots()));
            }
        });
        ComboBox<Classroom> room = combo(classrooms, AdminView::roomText, "Classroom");

        Button add = button("Add", () -> {
            // Everything is read first, so a typing mistake does not leave a half-made section.
            List<TimeSlot> parsed = parseSlots(slots.getText());
            Section request = request(id.getText().trim(), course, semester, instructor, quota, parsed);
            manager.createSection(request.getSectionId(), request.getCourse(), request.getSemester(),
                    request.getInstructorName(), request.getQuota());
            if (!parsed.isEmpty()) {
                try {
                    manager.updateSection(request);
                } catch (RuntimeException e) {
                    // The time slots were rejected: take the new section back out, so nothing is half-made.
                    manager.deleteSection(request.getSectionId());
                    throw e;
                }
            }
        });
        Button update = button("Update selected", () -> {
            Section target = selected(table, "section");
            sameKey(id, target.getSectionId(), "Section ID");
            warnStudents("now have a timetable conflict", manager.updateSection(
                    request(target.getSectionId(), course, semester, instructor, quota, parseSlots(slots.getText()))));
        });
        Button delete = button("Delete selected", () -> {
            Section target = selected(table, "section");
            if (confirm(target.getSectionId() + " will be deleted. Active enrollments will be treated as dropped. Continue?")) {
                List<Enrollment> dropped = manager.deleteSection(target.getSectionId());
                info(target.getSectionId() + " deleted; " + dropped.size() + " enrollment(s) dropped.");
            }
        });
        Button assign = button("Assign classroom to selected",
                () -> manager.assignClassroom(selected(table, "section"), chosen(room, "classroom")));
        Button unassign = button("Remove classroom from selected",
                () -> manager.unassignClassroom(selected(table, "section")));

        return page(table, row(id, course, semester, instructor, quota),
                row(slots, add, update, delete), row(room, assign, unassign));
    }

    // A new, unregistered Section carrying the form values; SectionManager copies them onto the registered one.
    private static Section request(String id, ComboBox<Course> course, ComboBox<Semester> semester,
                                   TextField instructor, TextField quota, List<TimeSlot> slots) {
        String name = instructor.getText().trim();
        Section request = new Section(id, chosen(course, "course"), chosen(semester, "semester"),
                name.isEmpty() ? null : name, number(quota, "Quota"));
        request.setTimeSlots(slots);
        return request;
    }

    private static List<TimeSlot> parseSlots(String text) {
        List<TimeSlot> slots = new ArrayList<>();
        for (String part : text.split(";")) {
            if (!part.isBlank()) {
                slots.add(TimeSlot.parse(part));
            }
        }
        return slots;
    }

    // ---------- classrooms ----------

    private Node classroomsTab() {
        TableView<Classroom> table = table(classrooms);
        column(table, "Room", Classroom::getRoomId);
        column(table, "Building", Classroom::getBuilding);
        column(table, "Capacity", c -> String.valueOf(c.getCapacity()));

        TextField roomId = field("Room (D101)");
        TextField building = field("Building (EEF)");
        TextField capacity = field("Capacity");
        table.getSelectionModel().selectedItemProperty().addListener((obs, old, c) -> {
            if (c != null) {
                roomId.setText(c.getRoomId());
                building.setText(c.getBuilding());
                capacity.setText(String.valueOf(c.getCapacity()));
            }
        });

        Button add = button("Add", () -> manager.createClassroom(roomId.getText().trim(),
                number(capacity, "Capacity"), building.getText().trim()));
        Button change = button("Change capacity of selected", () -> {
            Classroom target = selected(table, "classroom");
            sameKey(roomId, target.getRoomId(), "Room");
            sameKey(building, target.getBuilding(), "Building");
            manager.changeClassroomCapacity(target, number(capacity, "Capacity"));
        });

        return page(table, row(roomId, building, capacity, add, change));
    }

    // ---------- registration period ----------

    private Node registrationTab() {
        registrationSemester = combo(semesters, Semester::getName, "Semester");
        registrationSemester.valueProperty().addListener((obs, old, now) -> showRegistrationStatus());

        Button open = button("Open registration (30 days from today)", () -> {
            LocalDate today = LocalDate.now();
            manager.setRegistrationPeriod(chosen(registrationSemester, "semester"), today, today.plusDays(30));
        });
        Button close = button("Close registration", () -> {
            Semester semester = chosen(registrationSemester, "semester");
            LocalDate yesterday = LocalDate.now().minusDays(1);
            LocalDate start = semester.getRegistrationStart();
            // Ending yesterday closes registration now; the start moves back if it was later.
            manager.setRegistrationPeriod(semester,
                    start == null || start.isAfter(yesterday) ? yesterday : start, yesterday);
        });

        TextField newSemester = field("New semester (2026-2027 Spring)");
        newSemester.setPrefColumnCount(20);
        Button addSemester = button("Add semester", () -> {
            manager.createSemester(newSemester.getText());
            newSemester.clear();
        });

        VBox box = new VBox(12, row(registrationSemester, open, close), registrationStatus, row(newSemester, addSemester));
        box.setPadding(new Insets(12));
        return box;
    }

    private void showRegistrationStatus() {
        Semester s = registrationSemester == null ? null : registrationSemester.getValue();
        if (s == null) {
            registrationStatus.setText("Select a semester.");
            return;
        }
        if (s.getRegistrationStart() == null || s.getRegistrationEnd() == null) {
            registrationStatus.setText("Registration has not been opened yet.  (currently CLOSED)");
            return;
        }
        registrationStatus.setText("Registration dates: " + s.getRegistrationStart() + " — " + s.getRegistrationEnd()
                + (s.isRegistrationOpen() ? "  (currently OPEN)" : "  (currently CLOSED)"));
    }

    // ---------- report ----------

    private Node reportTab() {
        Label status = new Label("Report has not been generated yet.");
        TextArea text = new TextArea();
        text.setEditable(false);
        text.setStyle("-fx-font-family: monospace;");

        Button generate = new Button("Generate report");
        generate.setOnAction(event -> {
            pendingReports++;
            status.setText("Preparing report...");
            // Returns at once; the result arrives on the report thread and is handed to the GUI thread.
            reportGenerator.generateReportAsync().whenComplete((report, error) -> Platform.runLater(() -> {
                pendingReports--;
                if (error != null) {
                    status.setText("Report could not be prepared: " + error.getMessage());
                    return;
                }
                text.setText(report.toText());
                status.setText(pendingReports > 0 ? "Preparing report..."
                        : "Report ready (" + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")) + ")");
            }));
        });

        BorderPane pane = new BorderPane(text);
        pane.setTop(row(generate, status));
        pane.setPadding(new Insets(12));
        return pane;
    }

    // ---------- helpers ----------

    // Brings the lists up to date. Only added and removed objects change, so selected rows and
    // the values chosen in the drop-down lists stay as they are.
    private void refresh() {
        sync(courses, store.getCourses());
        sync(sections, store.getSections());
        sync(classrooms, store.getClassrooms());
        sync(semesters, store.getSemesters());
        for (TableView<?> table : tables) {
            table.refresh();
        }
        showRegistrationStatus();
    }

    // Compares by identity: the store holds one registered object per course, section and classroom.
    private static <T> void sync(ObservableList<T> shown, List<T> current) {
        shown.removeIf(item -> current.stream().noneMatch(c -> c == item));
        for (int i = 0; i < current.size(); i++) {
            if (i >= shown.size() || shown.get(i) != current.get(i)) {
                shown.add(i, current.get(i));
            }
        }
    }

    // Runs the action; any rejection from SectionManager is shown as a message. The tables are refreshed after.
    private Button button(String text, Runnable action) {
        Button button = new Button(text);
        button.setOnAction(event -> {
            try {
                action.run();
            } catch (RuntimeException e) {
                Alert alert = new Alert(Alert.AlertType.ERROR, e.getMessage(), ButtonType.OK);
                alert.setHeaderText("Operation failed");
                alert.showAndWait();
            }
            refresh();
        });
        return button;
    }

    private <T> TableView<T> table(ObservableList<T> items) {
        TableView<T> table = new TableView<>(items);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tables.add(table);
        return table;
    }

    private static <T> void column(TableView<T> table, String title, Function<T, String> value) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new SimpleStringProperty(value.apply(cell.getValue())));
        table.getColumns().add(column);
    }

    private static <T> ComboBox<T> combo(ObservableList<T> items, Function<T, String> label, String prompt) {
        ComboBox<T> combo = new ComboBox<>(items);
        combo.setPromptText(prompt);
        combo.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : label.apply(item));
            }
        });
        combo.setButtonCell(combo.getCellFactory().call(null));
        return combo;
    }

    private static TextField field(String prompt) {
        TextField field = new TextField();
        field.setPromptText(prompt);
        return field;
    }

    private static FlowPane row(Node... nodes) {
        FlowPane row = new FlowPane(8, 8, nodes);
        row.setPadding(new Insets(4, 0, 4, 0));
        return row;
    }

    private static BorderPane page(TableView<?> table, Node... controls) {
        BorderPane page = new BorderPane(table);
        VBox bottom = new VBox(4, controls);
        bottom.setPadding(new Insets(8, 0, 0, 0));
        page.setBottom(bottom);
        page.setPadding(new Insets(12));
        return page;
    }

    private static <T> T selected(TableView<T> table, String what) {
        T item = table.getSelectionModel().getSelectedItem();
        if (item == null) {
            throw new IllegalArgumentException("First select a " + what + " in the table.");
        }
        return item;
    }

    private static <T> T chosen(ComboBox<T> combo, String what) {
        if (combo.getValue() == null) {
            throw new IllegalArgumentException("Select a " + what + ".");
        }
        return combo.getValue();
    }

    // A code or ID cannot be changed: other records point to it. Stops an edit that would be ignored.
    private static void sameKey(TextField field, String current, String what) {
        if (!field.getText().trim().equals(current)) {
            throw new IllegalArgumentException(what + " cannot be changed (" + current
                    + "). Use Add for a new record.");
        }
    }

    private static int number(TextField field, String what) {
        try {
            return Integer.parseInt(field.getText().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(what + " must be a whole number: " + field.getText());
        }
    }

    private static String roomText(Classroom room) {
        return room == null ? "" : room.getBuilding() + "-" + room.getRoomId();
    }

    private static String slotsText(List<TimeSlot> slots) {
        return slots.stream().map(TimeSlot::toString).collect(Collectors.joining("; "));
    }

    private static boolean confirm(String question) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, question, ButtonType.YES, ButtonType.NO);
        alert.setHeaderText(null);
        return alert.showAndWait().orElse(ButtonType.NO) == ButtonType.YES;
    }

    // The change was made; this only tells staff whom it affects.
    private static void warnStudents(String problem, List<Student> students) {
        if (students.isEmpty()) {
            return;
        }
        String names = students.stream().map(s -> s.getStudentId() + " " + s.getName() + " " + s.getSurname())
                .collect(Collectors.joining("\n"));
        info("The change was saved. " + students.size() + " student(s) " + problem + ":\n" + names);
    }

    private static void info(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK);
        alert.setHeaderText(null);
        alert.showAndWait();
    }
}
