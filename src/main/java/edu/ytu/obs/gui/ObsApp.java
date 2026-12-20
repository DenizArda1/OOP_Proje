package edu.ytu.obs.gui;

import edu.ytu.obs.model.Staff;
import edu.ytu.obs.model.Student;
import edu.ytu.obs.persistence.DataStore;
import edu.ytu.obs.persistence.FilePersistenceManager;
import edu.ytu.obs.persistence.LoadResult;
import edu.ytu.obs.service.EnrollmentManager;
import edu.ytu.obs.service.PrerequisiteChecker;
import edu.ytu.obs.service.ReportGenerator;
import edu.ytu.obs.service.SectionManager;
import edu.ytu.obs.service.TimetableConflictChecker;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Stage;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — Initial JavaFX Application entry stub
// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — main window: load at start, auto-save, save on close, login and logout; UI texts translated to English
public class ObsApp extends Application {
    private final DataStore store = new DataStore();
    private final FilePersistenceManager files = FilePersistenceManager.getInstance();
    private SectionManager sectionManager;
    private EnrollmentManager enrollmentManager;
    // One generator for the whole run, so its queue rule holds across logins.
    private ReportGenerator reportGenerator;
    private Scene scene;

    @Override
    public void start(Stage stage) {
        LoadResult result;
        try {
            result = files.loadAll(store);
        } catch (RuntimeException e) {
            error("Data could not be loaded: " + e.getMessage());
            Platform.exit();
            return;
        }
        sectionManager = new SectionManager(store, new TimetableConflictChecker());
        enrollmentManager = new EnrollmentManager(store, new PrerequisiteChecker(), new TimetableConflictChecker());
        reportGenerator = new ReportGenerator(store);
        files.startAutoSave(store, e -> Platform.runLater(() -> error("Auto-save failed: " + e.getMessage())));

        scene = new Scene(new Region(), 1100, 700);
        showLogin();
        stage.setTitle("YTU OBS System");
        stage.setScene(scene);
        stage.setOnCloseRequest(event -> {
            files.stopAutoSave();
            try {
                files.saveAll(store);
            } catch (RuntimeException e) {
                Alert alert = new Alert(Alert.AlertType.CONFIRMATION,
                        "Save failed: " + e.getMessage() + "\nClose without saving?",
                        ButtonType.YES, ButtonType.NO);
                alert.setHeaderText(null);
                if (alert.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) {
                    event.consume();
                    files.startAutoSave(store,
                            ex -> Platform.runLater(() -> error("Auto-save failed: " + ex.getMessage())));
                }
            }
        });
        stage.show();

        if (result.rejectedRows() > 0) {
            warning(result.rejectedRows() + " row(s) could not be read and were skipped. Details: data/rejected.csv");
        }
    }

    private void showLogin() {
        scene.setRoot(new LoginView(store, this::showStudent, this::showStaff));
    }

    private void showStudent(Student student) {
        show(student.getName() + " " + student.getSurname() + " (" + student.getStudentId() + ")",
                new StudentPortalView(student, store, enrollmentManager));
    }

    private void showStaff(Staff staff) {
        show(staff.getName() + " " + staff.getSurname() + " — " + staff.getTitle(),
                new AdminView(store, sectionManager, reportGenerator));
    }

    // The signed-in user's name and a logout button above the screen.
    private void show(String user, Node content) {
        Label name = new Label(user);
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        Button logout = new Button("Log out");
        logout.setOnAction(event -> showLogin());
        HBox bar = new HBox(8, name, gap, logout);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(6, 12, 6, 12));
        BorderPane root = new BorderPane(content);
        root.setTop(bar);
        scene.setRoot(root);
    }

    private static void error(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    private static void warning(String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING, message, ButtonType.OK);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
