package edu.ytu.obs.gui;

import edu.ytu.obs.exception.EnrollmentException;
import edu.ytu.obs.model.Classroom;
import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.DayOfWeek;
import edu.ytu.obs.model.Enrollment;
import edu.ytu.obs.model.EnrollmentStatus;
import edu.ytu.obs.model.Keys;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.Student;
import edu.ytu.obs.model.TimeSlot;
import edu.ytu.obs.persistence.DataStore;
import edu.ytu.obs.rule.CreditLimitRule;
import edu.ytu.obs.service.EnrollmentManager;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Separator;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 22.12.2026 — Corrected after review: used Keys.fold for locale-safe Turkish search matching (e.g. "ışık" matches "Işık"), mutual selection clearing on Drop, and Semester filter scoping active credits
public class CourseSearchView extends BorderPane {

    private static final String ALL_DAYS_OPTION = "All Days";

    private final Student student;
    private final DataStore dataStore;
    private final EnrollmentManager enrollmentManager;
    private final Runnable onEnrollmentChanged;
    private final Runnable onViewTimetableRequested;

    private final ComboBox<Semester> semesterFilterCombo;
    private final TextField courseCodeFilterField;
    private final TextField instructorFilterField;
    private final ComboBox<String> dayFilterCombo;

    private final TableView<Section> sectionTable;
    private final ObservableList<Section> filteredSections;
    private final ListView<Enrollment> activeEnrollmentsList;
    private final Label studentCreditLabel;

    public CourseSearchView(Student student,
                            DataStore dataStore,
                            EnrollmentManager enrollmentManager,
                            Runnable onEnrollmentChanged,
                            Runnable onViewTimetableRequested) {
        this.student = Objects.requireNonNull(student, "student cannot be null");
        this.dataStore = Objects.requireNonNull(dataStore, "dataStore cannot be null");
        this.enrollmentManager = Objects.requireNonNull(enrollmentManager, "enrollmentManager cannot be null");
        this.onEnrollmentChanged = onEnrollmentChanged != null ? onEnrollmentChanged : () -> {};
        this.onViewTimetableRequested = onViewTimetableRequested != null ? onViewTimetableRequested : () -> {};

        setPadding(new Insets(14));

        // ==================== TOP: SEARCH & FILTERS ====================
        Label headerLabel = new Label("Course Search & Enrollment");
        headerLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

        semesterFilterCombo = createSemesterCombo();
        semesterFilterCombo.setOnAction(e -> refreshView());

        courseCodeFilterField = new TextField();
        courseCodeFilterField.setPromptText("Course code or title (e.g. BLM2012)");
        courseCodeFilterField.setPrefWidth(200);
        courseCodeFilterField.textProperty().addListener((obs, oldV, newV) -> applyFilters());

        instructorFilterField = new TextField();
        instructorFilterField.setPromptText("Instructor (e.g. Dr. Yildiz)");
        instructorFilterField.setPrefWidth(175);
        instructorFilterField.textProperty().addListener((obs, oldV, newV) -> applyFilters());

        dayFilterCombo = new ComboBox<>();
        dayFilterCombo.getItems().add(ALL_DAYS_OPTION);
        for (DayOfWeek day : DayOfWeek.values()) {
            dayFilterCombo.getItems().add(day.name());
        }
        dayFilterCombo.setValue(ALL_DAYS_OPTION);
        dayFilterCombo.setOnAction(e -> applyFilters());

        Button clearFiltersButton = new Button("Clear Filters");
        clearFiltersButton.setOnAction(e -> clearFilters());

        HBox filterBar = new HBox(10,
                new Label("Semester:"), semesterFilterCombo,
                new Label("Course:"), courseCodeFilterField,
                new Label("Instructor:"), instructorFilterField,
                new Label("Day:"), dayFilterCombo,
                clearFiltersButton);
        filterBar.setAlignment(Pos.CENTER_LEFT);
        filterBar.setPadding(new Insets(8, 0, 8, 0));

        setTop(new VBox(4, headerLabel, filterBar, new Separator()));

        // ==================== CENTER: SECTIONS TABLE + ACTIVE ENROLLMENTS ====================
        filteredSections = FXCollections.observableArrayList();
        sectionTable = createSectionTable();
        sectionTable.setItems(filteredSections);

        activeEnrollmentsList = createActiveEnrollmentsListView();
        activeEnrollmentsList.setPrefWidth(270);

        // Mutually exclusive selection so clicking an item on one side clears any stale selection on the other
        sectionTable.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            if (newSel != null) {
                activeEnrollmentsList.getSelectionModel().clearSelection();
            }
        });
        activeEnrollmentsList.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            if (newSel != null) {
                sectionTable.getSelectionModel().clearSelection();
            }
        });

        Label activeListTitle = new Label("My Active Enrollments");
        activeListTitle.setStyle("-fx-font-weight: bold;");
        VBox rightSidebar = new VBox(6, activeListTitle, activeEnrollmentsList);
        VBox.setVgrow(activeEnrollmentsList, Priority.ALWAYS);
        rightSidebar.setPadding(new Insets(0, 0, 0, 8));

        SplitPane centerSplit = new SplitPane(sectionTable, rightSidebar);
        centerSplit.setDividerPositions(0.74);
        BorderPane.setMargin(centerSplit, new Insets(10, 0, 10, 0));
        setCenter(centerSplit);

        // ==================== BOTTOM: ACTIONS & CREDIT SUMMARY ====================
        Button enrollButton = new Button("Enroll in Selected Section");
        enrollButton.setStyle("-fx-background-color: #2E7D32; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 8 16;");
        enrollButton.setOnAction(e -> handleEnroll());

        Button dropButton = new Button("Drop Selected Section");
        dropButton.setStyle("-fx-background-color: #C62828; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 8 16;");
        dropButton.setOnAction(e -> handleDrop());

        Button viewTimetableButton = new Button("View Timetable");
        viewTimetableButton.setStyle("-fx-padding: 8 14;");
        viewTimetableButton.setOnAction(e -> this.onViewTimetableRequested.run());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        studentCreditLabel = new Label();
        studentCreditLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold;");

        HBox bottomBar = new HBox(12, enrollButton, dropButton, viewTimetableButton, spacer, studentCreditLabel);
        bottomBar.setAlignment(Pos.CENTER_LEFT);
        bottomBar.setPadding(new Insets(8, 0, 0, 0));

        setBottom(new VBox(6, new Separator(), bottomBar));

        syncSemesters();
        refreshView();
    }

    private ComboBox<Semester> createSemesterCombo() {
        ComboBox<Semester> combo = new ComboBox<>();
        combo.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Semester item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : item.getName());
            }
        });
        combo.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(Semester item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : item.getName());
            }
        });
        return combo;
    }

    private ListView<Enrollment> createActiveEnrollmentsListView() {
        ListView<Enrollment> listView = new ListView<>();
        listView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Enrollment item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null || item.getSection() == null) {
                    setText(null);
                } else {
                    Section s = item.getSection();
                    setText(s.getSectionId() + " — " + s.getCourse().getTitle()
                            + " (" + s.getCourse().getCredits() + " cr)");
                }
            }
        });
        return listView;
    }

    private void syncSemesters() {
        Semester previous = semesterFilterCombo.getValue();
        List<Semester> available = new ArrayList<>(dataStore.getSemesters());
        semesterFilterCombo.setItems(FXCollections.observableArrayList(available));

        if (previous != null && available.contains(previous)) {
            semesterFilterCombo.setValue(previous);
        } else if (!available.isEmpty()) {
            Semester open = available.stream().filter(Semester::isRegistrationOpen).findFirst().orElse(available.get(0));
            semesterFilterCombo.setValue(open);
        }
    }

    private TableView<Section> createSectionTable() {
        TableView<Section> table = new TableView<>();
        table.setPlaceholder(new Label("No sections match the current filter."));

        TableColumn<Section, String> sectionIdCol = new TableColumn<>("Section");
        sectionIdCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getSectionId()));
        sectionIdCol.setPrefWidth(95);

        TableColumn<Section, String> codeCol = new TableColumn<>("Code");
        codeCol.setCellValueFactory(cell -> new SimpleStringProperty(
                cell.getValue().getCourse().getCourseCode()));
        codeCol.setPrefWidth(90);

        TableColumn<Section, String> titleCol = new TableColumn<>("Course Title");
        titleCol.setCellValueFactory(cell -> new SimpleStringProperty(
                cell.getValue().getCourse().getTitle()));
        titleCol.setPrefWidth(175);

        TableColumn<Section, String> creditCol = new TableColumn<>("Credits (Year)");
        creditCol.setCellValueFactory(cell -> {
            Course c = cell.getValue().getCourse();
            return new SimpleStringProperty(c.getCredits() + " cr (Year " + c.getTargetYear() + ")");
        });
        creditCol.setPrefWidth(100);

        TableColumn<Section, String> instructorCol = new TableColumn<>("Instructor");
        instructorCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getInstructorName()));
        instructorCol.setPrefWidth(130);

        TableColumn<Section, String> scheduleCol = new TableColumn<>("Schedule");
        scheduleCol.setCellValueFactory(cell -> new SimpleStringProperty(formatSchedule(cell.getValue())));
        scheduleCol.setPrefWidth(165);

        TableColumn<Section, String> roomCol = new TableColumn<>("Classroom");
        roomCol.setCellValueFactory(cell -> {
            Classroom r = cell.getValue().getClassroom();
            return new SimpleStringProperty(r == null ? "Unassigned" : r.getBuilding() + "-" + r.getRoomId());
        });
        roomCol.setPrefWidth(95);

        TableColumn<Section, String> quotaCol = new TableColumn<>("Enrolled / Quota");
        quotaCol.setCellValueFactory(cell -> new SimpleStringProperty(
                cell.getValue().getEnrolledCount() + " / " + cell.getValue().getQuota()));
        quotaCol.setPrefWidth(110);

        table.getColumns().addAll(List.of(
                sectionIdCol, codeCol, titleCol, creditCol, instructorCol, scheduleCol, roomCol, quotaCol
        ));
        return table;
    }

    private void handleEnroll() {
        Section selected = sectionTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "No Section Selected",
                    "Please select a section from the table to enroll.");
            return;
        }

        try {
            enrollmentManager.enroll(student, selected);
            refreshView();
            onEnrollmentChanged.run();
            showAlert(Alert.AlertType.INFORMATION, "Enrollment Successful",
                    "Successfully enrolled in " + selected.getSectionId()
                            + " (" + selected.getCourse().getTitle() + ").");
        } catch (EnrollmentException ex) {
            showAlert(Alert.AlertType.WARNING, "Enrollment Rejected", ex.getMessage());
        } catch (RuntimeException ex) {
            showAlert(Alert.AlertType.ERROR, "System Error", ex.getMessage());
        }
    }

    private void handleDrop() {
        Section selected = resolveSelectedSectionForDrop();
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "No Section Selected",
                    "Please select a section to drop from the table or from My Active Enrollments.");
            return;
        }

        try {
            enrollmentManager.drop(student, selected);
            refreshView();
            onEnrollmentChanged.run();
            showAlert(Alert.AlertType.INFORMATION, "Section Dropped",
                    "Dropped section " + selected.getSectionId() + " from active enrollments.");
        } catch (EnrollmentException ex) {
            showAlert(Alert.AlertType.WARNING, "Cannot Drop Section", ex.getMessage());
        }
    }

    private Section resolveSelectedSectionForDrop() {
        Enrollment activeSelection = activeEnrollmentsList.getSelectionModel().getSelectedItem();
        if (activeSelection != null && activeSelection.getSection() != null) {
            return activeSelection.getSection();
        }
        return sectionTable.getSelectionModel().getSelectedItem();
    }

    private void clearFilters() {
        courseCodeFilterField.clear();
        instructorFilterField.clear();
        dayFilterCombo.setValue(ALL_DAYS_OPTION);
        applyFilters();
    }

    public void refreshView() {
        if (semesterFilterCombo.getItems().size() != dataStore.getSemesters().size()) {
            syncSemesters();
        }
        applyFilters();
        sectionTable.refresh();

        Semester selectedSemester = semesterFilterCombo.getValue();
        activeEnrollmentsList.setItems(FXCollections.observableArrayList(getActiveEnrollments(selectedSemester)));

        double gpa = student.getTranscript().computeGpa();
        int activeCredits = student.getCurrentTotalCredits(selectedSemester);
        studentCreditLabel.setText(String.format(Locale.US,
                "%s %s (Year %d | GPA: %.2f)   |   Active Credits: %d / %d",
                student.getName(),
                student.getSurname(),
                student.getYear(),
                gpa,
                activeCredits,
                CreditLimitRule.DEFAULT_MAX_CREDITS
        ));
    }

    private void applyFilters() {
        Semester selectedSemester = semesterFilterCombo.getValue();
        String courseQuery = courseCodeFilterField.getText();
        String instrQuery = instructorFilterField.getText();
        String daySelection = dayFilterCombo.getValue();

        List<Section> matches = new ArrayList<>();
        for (Section sec : dataStore.getSections()) {
            if (!matchesSectionFilter(sec, selectedSemester, courseQuery, instrQuery, daySelection)) {
                continue;
            }
            matches.add(sec);
        }
        filteredSections.setAll(matches);
    }

    static boolean matchesSectionFilter(Section sec,
                                        Semester selectedSemester,
                                        String courseQueryRaw,
                                        String instructorQueryRaw,
                                        String daySelection) {
        if (selectedSemester != null && !selectedSemester.equals(sec.getSemester())) {
            return false;
        }
        String courseQuery = courseQueryRaw == null ? "" : Keys.fold(courseQueryRaw);
        if (!courseQuery.isEmpty()) {
            String code = Keys.fold(sec.getCourse().getCourseCode());
            String title = Keys.fold(sec.getCourse().getTitle());
            if ((code == null || !code.contains(courseQuery))
                    && (title == null || !title.contains(courseQuery))) {
                return false;
            }
        }
        String instrQuery = instructorQueryRaw == null ? "" : Keys.fold(instructorQueryRaw);
        if (!instrQuery.isEmpty()) {
            String instr = sec.getInstructorName() == null ? "" : Keys.fold(sec.getInstructorName());
            if (!instr.contains(instrQuery)) {
                return false;
            }
        }
        if (daySelection != null && !ALL_DAYS_OPTION.equals(daySelection)) {
            DayOfWeek requiredDay = DayOfWeek.valueOf(daySelection);
            return sec.getTimeSlots().stream().anyMatch(ts -> ts.getDay() == requiredDay);
        }
        return true;
    }

    private List<Enrollment> getActiveEnrollments(Semester semesterFilter) {
        return student.getCurrentEnrollments().stream()
                .filter(e -> e != null
                        && e.getStatus() == EnrollmentStatus.ACTIVE
                        && e.getSection() != null
                        && (semesterFilter == null || semesterFilter.equals(e.getSection().getSemester())))
                .collect(Collectors.toList());
    }

    private String formatSchedule(Section section) {
        if (section.getTimeSlots().isEmpty()) {
            return "-";
        }
        return section.getTimeSlots().stream()
                .map(TimeSlot::toString)
                .collect(Collectors.joining(", "));
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
