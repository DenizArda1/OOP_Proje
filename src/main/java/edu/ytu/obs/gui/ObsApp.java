package edu.ytu.obs.gui;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — Initial JavaFX Application entry stub
public class ObsApp extends Application {

    @Override
    public void start(Stage primaryStage) {
        Label welcomeLabel = new Label("BLM2012 Course Registration & Timetabling System");
        StackPane root = new StackPane(welcomeLabel);
        Scene scene = new Scene(root, 900, 600);

        primaryStage.setTitle("YTU OBS System");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
