package edu.ytu.obs.gui;

import edu.ytu.obs.model.Staff;
import edu.ytu.obs.model.Student;
import edu.ytu.obs.persistence.DataStore;
import edu.ytu.obs.service.PasswordHasher;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — login screen: staff first, then students, password checked with PasswordHasher; UI texts translated to English
public class LoginView extends VBox {

    public LoginView(DataStore store, Consumer<Student> onStudent, Consumer<Staff> onStaff) {
        setAlignment(Pos.CENTER);
        setSpacing(12);
        setPadding(new Insets(24));

        Label title = new Label("BLM2012 Course Registration System — Login");
        title.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");

        TextField idField = new TextField();
        idField.setPromptText("Student number or staff ID");
        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Password");
        Label message = new Label();
        message.setStyle("-fx-text-fill: #b00020;");

        GridPane form = new GridPane();
        form.setHgap(8);
        form.setVgap(8);
        form.setAlignment(Pos.CENTER);
        form.addRow(0, new Label("ID:"), idField);
        form.addRow(1, new Label("Password:"), passwordField);

        Button login = new Button("Log in");
        login.setDefaultButton(true);
        login.setOnAction(event -> {
            String id = idField.getText().trim();
            String password = passwordField.getText();
            passwordField.clear();
            // Staff first: a staff ID is never a student number.
            for (Staff staff : store.getStaffMembers()) {
                if (staff.getId().equals(id) && PasswordHasher.matches(password, staff.getPassword())) {
                    onStaff.accept(staff);
                    return;
                }
            }
            for (Student student : store.getStudents()) {
                if (student.getStudentId().equals(id) && PasswordHasher.matches(password, student.getPassword())) {
                    onStudent.accept(student);
                    return;
                }
            }
            // The same message for an unknown ID and a wrong password, so IDs cannot be guessed.
            message.setText("Incorrect ID or password.");
        });

        getChildren().addAll(title, form, login, message);
    }
}
