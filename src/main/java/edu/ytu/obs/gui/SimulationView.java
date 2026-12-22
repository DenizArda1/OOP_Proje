package edu.ytu.obs.gui;

import edu.ytu.obs.exception.EnrollmentException;
import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.Enrollment;
import edu.ytu.obs.model.EnrollmentStatus;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.Student;
import edu.ytu.obs.persistence.DataStore;
import edu.ytu.obs.service.EnrollmentManager;
import edu.ytu.obs.service.PrerequisiteChecker;
import edu.ytu.obs.service.TimetableConflictChecker;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Separator;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BiConsumer;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 22.12.2026 — Corrected after review: evaluated over-enrollment/lost-update warnings only after all simulation threads finish to eliminate transient mid-run false alarms, and extracted runSimulationBatch for JUnit verification
public class SimulationView extends BorderPane {

    static final int TOTAL_STUDENTS = 200;
    static final int[] SECTION_QUOTAS = {60, 20, 20, 30, 40};
    private static final String[] COURSE_CODES = {"BLM2012", "BLM2611", "BLM2642", "BLM2011", "MAT1071"};
    private static final String[] COURSE_TITLES = {
            "Object Oriented Programming",
            "Logic Circuits",
            "Differential Equations for Computer Engineers",
            "Statistics and Probability",
            "Mathematics 1"
    };
    private static final String[] SECTION_IDS = {
            "BLM2012-01",
            "BLM2611-01",
            "BLM2642-01",
            "BLM2011-01",
            "MAT1071-01"
    };
    private static final String[] SECTION_CODES = {
            "BLM2012-01 (Object Oriented Programming)",
            "BLM2611-01 (Logic Circuits)",
            "BLM2642-01 (Differential Equations for Computer Engineers)",
            "BLM2011-01 (Statistics and Probability)",
            "MAT1071-01 (Mathematics 1)"
    };

    record SimulationResult(List<Section> sections, int[] actualCounts, boolean inconsistencyDetected) {
    }

    private final CheckBox synchronizedCheckBox;
    private final Button runSimulationButton;
    private final Label statusHeaderLabel;
    private final Label bottomSummaryLabel;
    private final List<SectionBarRow> barRows;

    public SimulationView() {
        setPadding(new Insets(16));

        Label titleLabel = new Label("Scenario 1 — Simultaneous Enrollment Simulation (200 Student Threads)");
        titleLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

        Label subtitleLabel = new Label(
                "200 students each attempt enrollment via their own thread into a randomly chosen section (Quotas: 60, 20, 20, 30, 40).");
        subtitleLabel.setStyle("-fx-text-fill: #555555;");

        synchronizedCheckBox = new CheckBox("Synchronized (Hierarchical Locking Enabled)");
        synchronizedCheckBox.setSelected(true);
        synchronizedCheckBox.setStyle("-fx-font-weight: bold;");

        runSimulationButton = new Button("Run / Re-run Simulation");
        runSimulationButton.setStyle("-fx-background-color: #1976D2; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 8 16;");
        runSimulationButton.setOnAction(e -> startSimulation());

        statusHeaderLabel = new Label("Status: Ready to run.");
        statusHeaderLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #333333;");

        HBox controlsBox = new HBox(16, synchronizedCheckBox, runSimulationButton, statusHeaderLabel);
        controlsBox.setAlignment(Pos.CENTER_LEFT);
        controlsBox.setPadding(new Insets(10, 0, 10, 0));

        VBox topBox = new VBox(6, titleLabel, subtitleLabel, controlsBox, new Separator());
        setTop(topBox);

        VBox barsContainer = new VBox(14);
        barsContainer.setPadding(new Insets(16, 4, 16, 4));
        barRows = new ArrayList<>();
        for (int i = 0; i < SECTION_QUOTAS.length; i++) {
            SectionBarRow row = new SectionBarRow(SECTION_CODES[i], SECTION_QUOTAS[i]);
            barRows.add(row);
            barsContainer.getChildren().add(row.container);
        }
        setCenter(barsContainer);

        bottomSummaryLabel = new Label("Enrolled Students per Section: Not run yet.");
        bottomSummaryLabel.setWrapText(true);
        bottomSummaryLabel.setStyle("-fx-background-color: #F5F5F5; -fx-padding: 12; -fx-border-color: #DDDDDD; -fx-font-family: monospace;");

        VBox bottomBox = new VBox(8, new Separator(), bottomSummaryLabel);
        setBottom(bottomBox);
    }

    private void startSimulation() {
        final boolean useSynchronization = synchronizedCheckBox.isSelected();
        runSimulationButton.setDisable(true);
        synchronizedCheckBox.setDisable(true);
        statusHeaderLabel.setText("Running simulation... (" + (useSynchronization ? "SYNCHRONIZED" : "UNSYNCHRONIZED") + ")");
        statusHeaderLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #1976D2;");

        for (SectionBarRow row : barRows) {
            row.reset();
        }

        AtomicBoolean uiRefreshPending = new AtomicBoolean(false);
        Thread coordinatorThread = new Thread(() -> {
            SimulationResult finalResult = runSimulationBatch(useSynchronization, (simSections, simStore) -> {
                if (uiRefreshPending.compareAndSet(false, true)) {
                    Platform.runLater(() -> {
                        uiRefreshPending.set(false);
                        updateBarsLive(simSections, countActualActive(simSections, simStore), false);
                    });
                }
            });

            Platform.runLater(() -> {
                updateBarsLive(finalResult.sections(), finalResult.actualCounts(), true);
                runSimulationButton.setDisable(false);
                synchronizedCheckBox.setDisable(false);
            });
        }, "Simulation-Coordinator-Thread");
        coordinatorThread.setDaemon(true);
        coordinatorThread.start();
    }

    /**
     * Executes one full 200-thread simulation batch against an isolated DataStore and returns the final snapshot.
     * Package-private so JUnit 5 tests can verify both synchronized and unsynchronized simulation runs directly.
     */
    static SimulationResult runSimulationBatch(boolean useSynchronization,
                                               BiConsumer<List<Section>, DataStore> onProgress) {
        DataStore simStore = new DataStore();
        Semester openSem = new Semester("2026-2027 Fall", LocalDate.now().minusDays(2), LocalDate.now().plusDays(5));
        simStore.getSemesters().add(openSem);

        List<Section> simSections = new ArrayList<>();
        for (int i = 0; i < SECTION_QUOTAS.length; i++) {
            Course c = new Course(COURSE_CODES[i], COURSE_TITLES[i], 3, 2);
            simStore.getCourses().add(c);
            Section sec = new Section(SECTION_IDS[i], c, openSem, "Prof. Sim " + (i + 1), SECTION_QUOTAS[i]);
            simStore.getSections().add(sec);
            simSections.add(sec);
        }

        List<Student> simStudents = new ArrayList<>(TOTAL_STUDENTS);
        for (int i = 1; i <= TOTAL_STUDENTS; i++) {
            Student s = new Student(String.format("SIM-%03d", i), "Student" + i, "Sim", "1234", 2);
            simStore.getStudents().add(s);
            simStudents.add(s);
        }

        EnrollmentManager simManager = new EnrollmentManager(
                simStore, new PrerequisiteChecker(), new TimetableConflictChecker());

        CountDownLatch readyLatch = new CountDownLatch(TOTAL_STUDENTS);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(TOTAL_STUDENTS);

        for (int i = 0; i < TOTAL_STUDENTS; i++) {
            final Student student = simStudents.get(i);
            Thread studentThread = new Thread(() -> {
                readyLatch.countDown();
                try {
                    startGate.await();
                    LockSupport.parkNanos(ThreadLocalRandom.current().nextLong(0, 2_500_000L));
                    int sectionIndex = pickRandomSectionIndex();
                    Section chosenSection = simSections.get(sectionIndex);

                    if (useSynchronization) {
                        simManager.enroll(student, chosenSection);
                    } else {
                        simManager.enrollUnsynchronized(student, chosenSection);
                    }
                } catch (EnrollmentException ignored) {
                    // Expected when quota fills up
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } finally {
                    if (onProgress != null) {
                        onProgress.accept(simSections, simStore);
                    }
                    doneLatch.countDown();
                }
            }, "Student-Sim-Thread-" + (i + 1));
            studentThread.start();
        }

        try {
            readyLatch.await();
            startGate.countDown();
            doneLatch.await();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }

        int[] actualCounts = countActualActive(simSections, simStore);
        boolean inconsistency = false;
        for (int i = 0; i < simSections.size(); i++) {
            Section sec = simSections.get(i);
            if (sec.getEnrolledCount() > sec.getQuota()
                    || actualCounts[i] > sec.getQuota()
                    || sec.getEnrolledCount() != actualCounts[i]) {
                inconsistency = true;
                break;
            }
        }
        return new SimulationResult(simSections, actualCounts, inconsistency);
    }

    private static int[] countActualActive(List<Section> sections, DataStore simStore) {
        int[] actualCounts = new int[sections.size()];
        for (Enrollment e : simStore.getEnrollments()) {
            if (e.getStatus() == EnrollmentStatus.ACTIVE) {
                for (int i = 0; i < sections.size(); i++) {
                    if (sections.get(i) == e.getSection()) {
                        actualCounts[i]++;
                        break;
                    }
                }
            }
        }
        return actualCounts;
    }

    private static int pickRandomSectionIndex() {
        int roll = ThreadLocalRandom.current().nextInt(100);
        if (roll < 38) return 0; // Quota 60 (~76 attempts)
        if (roll < 52) return 1; // Quota 20 (~28 attempts)
        if (roll < 66) return 2; // Quota 20 (~28 attempts)
        if (roll < 82) return 3; // Quota 30 (~32 attempts)
        return 4;                // Quota 40 (~36 attempts)
    }

    private void updateBarsLive(List<Section> sections, int[] actualCounts, boolean finished) {
        StringBuilder summary = new StringBuilder();
        boolean inconsistencyDetected = false;

        for (int i = 0; i < sections.size(); i++) {
            Section sec = sections.get(i);
            int reported = sec.getEnrolledCount();
            int actual = actualCounts[i];
            int quota = sec.getQuota();

            // Evaluate race-condition warnings ONLY once all threads finish so separate mid-flight reads
            // of enrolledCount vs enrollments list never flash false-positive "LOST UPDATE!" during synchronized runs
            boolean overQuota = finished && (reported > quota || actual > quota);
            boolean lostUpdate = finished && (reported != actual);
            if (overQuota || lostUpdate) {
                inconsistencyDetected = true;
            }

            barRows.get(i).update(reported, actual, quota, finished, overQuota, lostUpdate);

            if (finished) {
                summary.append(String.format("%s -> Enrolled Count: %d/%d | Actual Active Records: %d",
                        SECTION_CODES[i], reported, quota, actual));
                if (overQuota) {
                    summary.append(" [OVER-ENROLLMENT!]");
                }
                if (lostUpdate) {
                    summary.append(" [LOST UPDATE!]");
                }
            } else {
                summary.append(String.format("%s -> Enrolling... %d/%d",
                        SECTION_CODES[i], reported, quota));
            }
            if (i < sections.size() - 1) {
                summary.append("\n");
            }
        }

        bottomSummaryLabel.setText(summary.toString());

        if (finished) {
            if (inconsistencyDetected) {
                statusHeaderLabel.setText("Completed: Race condition detected! (Over-enrollment / Lost updates)");
                statusHeaderLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #D32F2F;");
            } else {
                statusHeaderLabel.setText("Completed: All section quotas and counts are 100% consistent.");
                statusHeaderLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #2E7D32;");
            }
        }
    }

    private static class SectionBarRow {
        final VBox container;
        final Label titleLabel;
        final ProgressBar progressBar;
        final Label countBadgeLabel;
        final int quota;
        final String sectionTitle;

        SectionBarRow(String sectionTitle, int quota) {
            this.sectionTitle = sectionTitle;
            this.quota = quota;

            titleLabel = new Label(sectionTitle + " (Quota: " + quota + ")");
            titleLabel.setStyle("-fx-font-weight: bold;");

            progressBar = new ProgressBar(0.0);
            progressBar.setMaxWidth(Double.MAX_VALUE);
            progressBar.setPrefHeight(22);
            HBox.setHgrow(progressBar, Priority.ALWAYS);

            countBadgeLabel = new Label("0 / " + quota);
            countBadgeLabel.setMinWidth(250);
            countBadgeLabel.setAlignment(Pos.CENTER_RIGHT);
            countBadgeLabel.setStyle("-fx-font-family: monospace; -fx-font-weight: bold;");

            HBox barLine = new HBox(12, progressBar, countBadgeLabel);
            barLine.setAlignment(Pos.CENTER_LEFT);

            container = new VBox(4, titleLabel, barLine);
        }

        void reset() {
            progressBar.setProgress(0.0);
            progressBar.setStyle("-fx-accent: #1976D2;");
            countBadgeLabel.setText("0 / " + quota);
            countBadgeLabel.setStyle("-fx-font-family: monospace; -fx-font-weight: bold; -fx-text-fill: #333333;");
        }

        void update(int reportedCount, int actualCount, int quota, boolean finished, boolean overQuota, boolean lostUpdate) {
            int displayMax = finished ? Math.max(reportedCount, actualCount) : reportedCount;
            double progress = quota == 0 ? 0.0 : Math.min(1.0, (double) displayMax / quota);
            progressBar.setProgress(progress);

            if (overQuota || lostUpdate) {
                progressBar.setStyle("-fx-accent: #D32F2F;");
                countBadgeLabel.setText(String.format("Count: %d/%d (Actual: %d) !", reportedCount, quota, actualCount));
                countBadgeLabel.setStyle("-fx-font-family: monospace; -fx-font-weight: bold; -fx-text-fill: #D32F2F;");
            } else if (finished && reportedCount == quota) {
                progressBar.setStyle("-fx-accent: #2E7D32;");
                countBadgeLabel.setText(String.format("%d / %d (FULL)", reportedCount, quota));
                countBadgeLabel.setStyle("-fx-font-family: monospace; -fx-font-weight: bold; -fx-text-fill: #2E7D32;");
            } else {
                progressBar.setStyle("-fx-accent: #1976D2;");
                countBadgeLabel.setText(String.format("%d / %d", reportedCount, quota));
                countBadgeLabel.setStyle("-fx-font-family: monospace; -fx-font-weight: bold; -fx-text-fill: #333333;");
            }
        }
    }
}
