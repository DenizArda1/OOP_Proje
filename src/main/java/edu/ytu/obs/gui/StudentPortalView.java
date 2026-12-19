package edu.ytu.obs.gui;

import edu.ytu.obs.model.Student;
import edu.ytu.obs.persistence.DataStore;
import edu.ytu.obs.service.EnrollmentManager;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 19.12.2026 — No corrections after review; verified TabPane integration and live timetable refresh callback
public class StudentPortalView extends TabPane {

    private final CourseSearchView courseSearchView;
    private final MyTimetableView myTimetableView;
    private final SimulationView simulationView;

    public StudentPortalView(Student student, DataStore dataStore, EnrollmentManager enrollmentManager) {
        setTabClosingPolicy(TabClosingPolicy.UNAVAILABLE);

        this.myTimetableView = new MyTimetableView(student);
        this.simulationView = new SimulationView();

        Tab timetableTab = new Tab("Ders Programım", myTimetableView);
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

        Tab searchTab = new Tab("Ders Arama ve Kayıt", courseSearchView);
        Tab simulationTab = new Tab("Senaryo 1 — Eşzamanlı Kayıt Simülasyonu", simulationView);

        getTabs().addAll(searchTab, timetableTab, simulationTab);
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
