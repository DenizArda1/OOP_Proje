package edu.ytu.obs.gui;

import edu.ytu.obs.model.Classroom;
import edu.ytu.obs.model.DayOfWeek;
import edu.ytu.obs.model.Enrollment;
import edu.ytu.obs.model.EnrollmentStatus;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.Student;
import edu.ytu.obs.model.TimeSlot;
import edu.ytu.obs.persistence.DataStore;
import edu.ytu.obs.service.TimetableConflictChecker;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.VBox;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 22.12.2026 — Corrected after review: added Semester selector filtering active sections per semester so courses from different semesters do not falsely conflict on the weekly grid
public class MyTimetableView extends BorderPane {

    private static final int START_HOUR = 8;
    private static final int END_HOUR = 18;

    private final Student student;
    private final DataStore dataStore;
    private final TimetableConflictChecker conflictChecker = new TimetableConflictChecker();
    private final ComboBox<Semester> semesterCombo;
    private final GridPane timetableGrid;
    private final Label conflictWarningBanner;

    public MyTimetableView(Student student) {
        this(student, null);
    }

    public MyTimetableView(Student student, DataStore dataStore) {
        this.student = Objects.requireNonNull(student, "student cannot be null");
        this.dataStore = dataStore;
        setPadding(new Insets(14));

        Label titleLabel = new Label("My Weekly Timetable (08:00 – 18:00)");
        titleLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

        semesterCombo = createSemesterCombo();
        semesterCombo.setOnAction(e -> renderGrid());

        Button refreshButton = new Button("Refresh Timetable");
        refreshButton.setOnAction(e -> refreshTimetable());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox headerRow = new HBox(10, titleLabel, spacer, new Label("Semester:"), semesterCombo, refreshButton);
        headerRow.setAlignment(Pos.CENTER_LEFT);

        conflictWarningBanner = new Label();
        conflictWarningBanner.setMaxWidth(Double.MAX_VALUE);
        conflictWarningBanner.setWrapText(true);
        conflictWarningBanner.setVisible(false);
        conflictWarningBanner.setManaged(false);
        conflictWarningBanner.setStyle(
                "-fx-background-color: #FFF176; -fx-border-color: #FBC02D; -fx-border-width: 1.5; "
                        + "-fx-text-fill: #333333; -fx-font-weight: bold; -fx-padding: 8 12;");

        setTop(new VBox(8, headerRow, conflictWarningBanner, new Separator()));

        timetableGrid = new GridPane();
        timetableGrid.setHgap(4);
        timetableGrid.setVgap(4);
        timetableGrid.setPadding(new Insets(10, 4, 10, 4));
        configureGridConstraints();

        ScrollPane scrollPane = new ScrollPane(timetableGrid);
        scrollPane.setFitToWidth(true);
        scrollPane.setStyle("-fx-background-color: transparent;");
        setCenter(scrollPane);

        refreshTimetable();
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

    private void syncSemesters() {
        Semester current = semesterCombo.getValue();
        Set<Semester> all = new LinkedHashSet<>();
        if (dataStore != null) {
            all.addAll(dataStore.getSemesters());
        }
        for (Enrollment e : student.getCurrentEnrollments()) {
            if (e != null && e.getStatus() == EnrollmentStatus.ACTIVE
                    && e.getSection() != null && e.getSection().getSemester() != null) {
                all.add(e.getSection().getSemester());
            }
        }
        List<Semester> list = new ArrayList<>(all);
        semesterCombo.setItems(FXCollections.observableArrayList(list));

        if (current != null && list.contains(current)) {
            semesterCombo.setValue(current);
        } else if (!list.isEmpty()) {
            Semester open = list.stream().filter(Semester::isRegistrationOpen).findFirst().orElse(list.get(0));
            semesterCombo.setValue(open);
        }
    }

    private void configureGridConstraints() {
        ColumnConstraints timeCol = new ColumnConstraints();
        timeCol.setMinWidth(105);
        timeCol.setPrefWidth(110);
        timetableGrid.getColumnConstraints().add(timeCol);

        for (int i = 0; i < DayOfWeek.values().length; i++) {
            ColumnConstraints dayCol = new ColumnConstraints();
            dayCol.setHgrow(Priority.ALWAYS);
            dayCol.setPercentWidth(18.0);
            timetableGrid.getColumnConstraints().add(dayCol);
        }

        RowConstraints headerRow = new RowConstraints();
        headerRow.setMinHeight(34);
        timetableGrid.getRowConstraints().add(headerRow);

        for (int hour = START_HOUR; hour < END_HOUR; hour++) {
            RowConstraints slotRow = new RowConstraints();
            slotRow.setMinHeight(48);
            slotRow.setVgrow(Priority.ALWAYS);
            timetableGrid.getRowConstraints().add(slotRow);
        }
    }

    public void refreshTimetable() {
        syncSemesters();
        renderGrid();
    }

    private void renderGrid() {
        timetableGrid.getChildren().clear();

        // Column headers: Time + MON..FRI
        timetableGrid.add(createHeaderCell("Time"), 0, 0);
        DayOfWeek[] days = DayOfWeek.values();
        for (int d = 0; d < days.length; d++) {
            timetableGrid.add(createHeaderCell(formatDayTitle(days[d])), d + 1, 0);
        }

        List<Section> activeSections = filterActiveSectionsBySemester(student, semesterCombo.getValue());
        Set<String> conflictingPairs = detectConflictingSectionPairs(activeSections);

        for (int hour = START_HOUR; hour < END_HOUR; hour++) {
            int rowIndex = (hour - START_HOUR) + 1;
            LocalTime slotStart = LocalTime.of(hour, 0);
            LocalTime slotEnd = LocalTime.of(hour + 1, 0);

            Label hourCell = new Label(String.format("%02d:00 - %02d:00", hour, hour + 1));
            hourCell.setAlignment(Pos.CENTER);
            hourCell.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
            hourCell.setStyle("-fx-background-color: #ECEFF1; -fx-border-color: #CFD8DC; -fx-font-weight: bold; -fx-padding: 6;");
            timetableGrid.add(hourCell, 0, rowIndex);

            for (int d = 0; d < days.length; d++) {
                DayOfWeek day = days[d];
                TimeSlot cellWindow = new TimeSlot(day, slotStart, slotEnd);
                List<Section> matchingSections = findSectionsInWindow(activeSections, cellWindow);

                VBox cellBox = buildGridCell(matchingSections, cellWindow);
                timetableGrid.add(cellBox, d + 1, rowIndex);
            }
        }

        if (!conflictingPairs.isEmpty()) {
            conflictWarningBanner.setText("TIMETABLE CONFLICT WARNING: " + String.join("  |  ", conflictingPairs));
            conflictWarningBanner.setVisible(true);
            conflictWarningBanner.setManaged(true);
        } else {
            conflictWarningBanner.setVisible(false);
            conflictWarningBanner.setManaged(false);
        }
    }

    private VBox buildGridCell(List<Section> matchingSections, TimeSlot cellWindow) {
        VBox box = new VBox(3);
        box.setPadding(new Insets(5));
        box.setAlignment(Pos.CENTER);
        box.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        if (matchingSections.isEmpty()) {
            box.setStyle("-fx-background-color: #FFFFFF; -fx-border-color: #E0E0E0;");
            return box;
        }

        boolean hasConflict = hasCellConflict(matchingSections, cellWindow);
        if (hasConflict) {
            box.setStyle("-fx-background-color: #FFF176; -fx-border-color: #FBC02D; -fx-border-width: 2;");
            Label warnBadge = new Label("CONFLICT!");
            warnBadge.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #5D4037;");
            box.getChildren().add(warnBadge);
        } else {
            box.setStyle("-fx-background-color: #E3F2FD; -fx-border-color: #90CAF9; -fx-border-width: 1;");
        }

        for (Section sec : matchingSections) {
            Classroom r = sec.getClassroom();
            String roomText = (r == null) ? "" : " [" + r.getBuilding() + "-" + r.getRoomId() + "]";
            Label secLabel = new Label(sec.getSectionId() + roomText + "\n" + sec.getCourse().getTitle());
            secLabel.setWrapText(true);
            secLabel.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #212121;");
            box.getChildren().add(secLabel);
        }
        return box;
    }

    /**
     * Returns active sections of the student belonging to the selected semester
     * (or all active sections if semesterFilter is null).
     */
    static List<Section> filterActiveSectionsBySemester(Student student, Semester semesterFilter) {
        return student.getCurrentEnrollments().stream()
                .filter(e -> e != null
                        && e.getStatus() == EnrollmentStatus.ACTIVE
                        && e.getSection() != null
                        && (semesterFilter == null || semesterFilter.equals(e.getSection().getSemester())))
                .map(Enrollment::getSection)
                .collect(Collectors.toList());
    }

    /**
     * Returns true only if at least two sections in this cell have slots that overlap both the cell window
     * and each other (preventing false-positive conflicts for back-to-back sub-hour slots like 09:30-11:30 and 11:30-13:30).
     */
    static boolean hasCellConflict(List<Section> matchingSections, TimeSlot cellWindow) {
        for (int i = 0; i < matchingSections.size(); i++) {
            Section a = matchingSections.get(i);
            for (int j = i + 1; j < matchingSections.size(); j++) {
                Section b = matchingSections.get(j);
                if (sectionsOverlapInWindow(a, b, cellWindow)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean sectionsOverlapInWindow(Section a, Section b, TimeSlot cellWindow) {
        for (TimeSlot slotA : a.getTimeSlots()) {
            if (!slotA.overlapsWith(cellWindow)) {
                continue;
            }
            for (TimeSlot slotB : b.getTimeSlots()) {
                if (slotB.overlapsWith(cellWindow) && slotA.overlapsWith(slotB)) {
                    return true;
                }
            }
        }
        return false;
    }

    private List<Section> findSectionsInWindow(List<Section> activeSections, TimeSlot cellWindow) {
        List<Section> matches = new ArrayList<>();
        for (Section sec : activeSections) {
            for (TimeSlot slot : sec.getTimeSlots()) {
                if (slot.overlapsWith(cellWindow)) {
                    matches.add(sec);
                    break;
                }
            }
        }
        return matches;
    }

    private Set<String> detectConflictingSectionPairs(List<Section> activeSections) {
        Set<String> pairs = new LinkedHashSet<>();
        for (Section sec : activeSections) {
            for (Section conflict : conflictChecker.findStudentConflicts(student, sec)) {
                if (!sec.equals(conflict) && activeSections.contains(conflict)) {
                    String first = sec.getSectionId();
                    String second = conflict.getSectionId();
                    String ordered = first.compareTo(second) <= 0
                            ? first + " with " + second
                            : second + " with " + first;
                    pairs.add(ordered);
                }
            }
        }
        return pairs;
    }

    private Label createHeaderCell(String text) {
        Label label = new Label(text);
        label.setAlignment(Pos.CENTER);
        label.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        label.setStyle("-fx-background-color: #263238; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 8;");
        return label;
    }

    private String formatDayTitle(DayOfWeek day) {
        return switch (day) {
            case MON -> "Monday (MON)";
            case TUE -> "Tuesday (TUE)";
            case WED -> "Wednesday (WED)";
            case THU -> "Thursday (THU)";
            case FRI -> "Friday (FRI)";
        };
    }
}
