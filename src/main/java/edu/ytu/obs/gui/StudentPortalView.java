package edu.ytu.obs.gui;

import edu.ytu.obs.model.Student;
import edu.ytu.obs.persistence.DataStore;
import edu.ytu.obs.service.EnrollmentManager;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 22.12.2026 — Passed DataStore into MyTimetableView for multi-semester filtering
public class StudentPortalView extends TabPane {

    private final CourseSearchView courseSearchView;
    private final MyTimetableView myTimetableView;
    private final SimulationView simulationView;

    public StudentPortalView(Student student, DataStore dataStore, EnrollmentManager enrollmentManager) {
        setTabClosingPolicy(TabClosingPolicy.UNAVAILABLE);

        this.myTimetableView = new MyTimetableView(student, dataStore);
        this.simulationView = new SimulationView();

        Tab timetableTab = new Tab("My Timetable", myTimetableView);
        this.courseSearchView = new CourseSearchView(
                student,
                dataStore,
                enrollmentManager,
                myTimetableView::refreshTimetable,
                () -> {
                    myTimetableView.refreshTimetable();
                    getSelectionModel().select(timetableTab);
                }
        );

        Tab searchTab = new Tab("Course Search & Enrollment", courseSearchView);
        Tab simulationTab = new Tab("Scenario 1 — Concurrency Simulation", simulationView);

        getTabs().addAll(searchTab, timetableTab, simulationTab);
        getSelectionModel().selectedItemProperty().addListener((obs, oldTab, newTab) -> {
            if (newTab == searchTab) {
                courseSearchView.refreshView();
            } else if (newTab == timetableTab) {
                myTimetableView.refreshTimetable();
            }
        });
    }

    public CourseSearchView getCourseSearchView() {
        return courseSearchView;
    }

    public MyTimetableView getMyTimetableView() {
        return myTimetableView;
    }

    public SimulationView getSimulationView() {
        return simulationView;
    }
}
