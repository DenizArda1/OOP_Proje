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

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 19.12.2026 — Corrected after review: coalesced concurrent JavaFX UI refresh requests via AtomicBoolean uiRefreshPending to prevent 200-thread UI queue flooding and lock contention on simStore.getEnrollments()
public class SimulationView extends BorderPane {

    private static final int TOTAL_STUDENTS = 200;
    private static final int[] SECTION_QUOTAS = {60, 20, 20, 30, 40};
    private static final String[] SECTION_CODES = {
            "BLM2012-1 (OOP)",
            "BLM2021-1 (Veri Yapıları)",
            "BLM2021-2 (Veri Yapıları)",
            "MAT1071-1 (Kalkülüs I)",
            "FIZ1001-1 (Fizik I)"
    };

    private final CheckBox synchronizedCheckBox;
    private final Button runSimulationButton;
    private final Label statusHeaderLabel;
    private final Label bottomSummaryLabel;
    private final List<SectionBarRow> barRows;

    public SimulationView() {
        setPadding(new Insets(16));

        Label titleLabel = new Label("Senaryo 1 — Eşzamanlı Ders Kaydı Simülasyonu (200 Öğrenci Thread'i)");
        titleLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

        Label subtitleLabel = new Label(
                "200 öğrenci kendi thread'i üzerinden 5 şubeden rastgele birine kayıt olmaya çalışır (Kontenjanlar: 60, 20, 20, 30, 40).");
        subtitleLabel.setStyle("-fx-text-fill: #555555;");

        synchronizedCheckBox = new CheckBox("Synchronized (Hiyerarşik Kilitleme Aktif)");
        synchronizedCheckBox.setSelected(true);
        synchronizedCheckBox.setStyle("-fx-font-weight: bold;");

        runSimulationButton = new Button("Simülasyonu Çalıştır / Tekrarla");
        runSimulationButton.setStyle("-fx-background-color: #1976D2; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 8 16;");
        runSimulationButton.setOnAction(e -> startSimulation());

        statusHeaderLabel = new Label("Durum: Başlatılmaya hazır.");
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

        bottomSummaryLabel = new Label("Şube Başına Kayıt Özeti: Henüz çalıştırılmadı.");
        bottomSummaryLabel.setWrapText(true);
        bottomSummaryLabel.setStyle("-fx-background-color: #F5F5F5; -fx-padding: 12; -fx-border-color: #DDDDDD; -fx-font-family: monospace;");

        VBox bottomBox = new VBox(8, new Separator(), bottomSummaryLabel);
        setBottom(bottomBox);
    }

    private void startSimulation() {
        final boolean useSynchronization = synchronizedCheckBox.isSelected();
        runSimulationButton.setDisable(true);
        synchronizedCheckBox.setDisable(true);
        statusHeaderLabel.setText("Simülasyon çalışıyor... (" + (useSynchronization ? "SYNCHRONIZED" : "UNSYNCHRONIZED") + ")");
        statusHeaderLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #1976D2;");

        for (SectionBarRow row : barRows) {
            row.reset();
        }

        // Build isolated simulation DataStore so real student enrollments are untouched
        DataStore simStore = new DataStore();
        Semester openSem = new Semester("2026-2027 Fall", LocalDate.now().minusDays(2), LocalDate.now().plusDays(5));
        simStore.getSemesters().add(openSem);

        List<Section> simSections = new ArrayList<>();
        for (int i = 0; i < SECTION_QUOTAS.length; i++) {
            Course c = new Course("SIM" + (i + 1), SECTION_CODES[i], 3, 1);
            simStore.getCourses().add(c);
            Section sec = new Section("SEC-" + (i + 1), c, openSem, "Prof. Sim " + (i + 1), SECTION_QUOTAS[i]);
            simStore.getSections().add(sec);
            simSections.add(sec);
        }

        List<Student> simStudents = new ArrayList<>(TOTAL_STUDENTS);
        for (int i = 1; i <= TOTAL_STUDENTS; i++) {
            Student s = new Student(String.format("SIM-%03d", i), "Ogrenci" + i, "Sim", "1234", 2);
            simStore.getStudents().add(s);
            simStudents.add(s);
        }

        TimetableConflictChecker noConflictChecker = new TimetableConflictChecker() {
            @Override
            public boolean hasStudentConflict(Student student, Section candidate) {
                return false;
            }
        };
        EnrollmentManager simManager = new EnrollmentManager(simStore, new PrerequisiteChecker(), noConflictChecker);

        Thread coordinatorThread = new Thread(() -> {
            CountDownLatch readyLatch = new CountDownLatch(TOTAL_STUDENTS);
            CountDownLatch startGate = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(TOTAL_STUDENTS);
            AtomicBoolean uiRefreshPending = new AtomicBoolean(false);

            for (int i = 0; i < TOTAL_STUDENTS; i++) {
                final Student student = simStudents.get(i);
                Thread studentThread = new Thread(() -> {
                    readyLatch.countDown();
                    try {
                        startGate.await();
                        // Small random jitter (0..2.5 ms) so threads collide around quota boundaries realistically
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
                        if (uiRefreshPending.compareAndSet(false, true)) {
                            Platform.runLater(() -> {
                                uiRefreshPending.set(false);
                                updateBarsLive(simSections, simStore, false);
                            });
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

            Platform.runLater(() -> {
                updateBarsLive(simSections, simStore, true);
                runSimulationButton.setDisable(false);
                synchronizedCheckBox.setDisable(false);
            });
        }, "Simulation-Coordinator-Thread");
        coordinatorThread.setDaemon(true);
        coordinatorThread.start();
    }

    /**
     * Randomly selects one of the 5 sections, weighting choice proportionally to quota so all 5 sections
     * (including the 60-quota section) experience heavy contention from the 200 concurrent student threads.
     */
    private int pickRandomSectionIndex() {
        int roll = ThreadLocalRandom.current().nextInt(100);
        if (roll < 38) return 0; // Quota 60 (~76 attempts)
        if (roll < 52) return 1; // Quota 20 (~28 attempts)
        if (roll < 66) return 2; // Quota 20 (~28 attempts)
        if (roll < 82) return 3; // Quota 30 (~32 attempts)
        return 4;                // Quota 40 (~36 attempts)
    }

    private void updateBarsLive(List<Section> sections, DataStore simStore, boolean finished) {
        StringBuilder summary = new StringBuilder();
        boolean inconsistencyDetected = false;

        int[] actualCounts = new int[sections.size()];
        // Lock-free snapshot iteration over DataStore's thread-safe CopyOnWriteArrayList
        for (Enrollment e : simStore.getEnrollments()) {
            if (e.getStatus() == EnrollmentStatus.ACTIVE) {
                int idx = sections.indexOf(e.getSection());
                if (idx >= 0) {
                    actualCounts[idx]++;
                }
            }
        }

        for (int i = 0; i < sections.size(); i++) {
            Section sec = sections.get(i);
            int reported = sec.getEnrolledCount();
            int actual = actualCounts[i];
            int quota = sec.getQuota();

            boolean overQuota = reported > quota || actual > quota;
            boolean lostUpdate = reported != actual;
            if (overQuota || lostUpdate) {
                inconsistencyDetected = true;
            }

            barRows.get(i).update(reported, actual, quota, overQuota, lostUpdate);

            summary.append(String.format("%s -> Sayaç: %d/%d | Gerçek Aktif Kayıt: %d",
                    SECTION_CODES[i], reported, quota, actual));
            if (overQuota) {
                summary.append(" [KONTENJAN AŞIMI!]");
            }
            if (lostUpdate) {
                summary.append(" [KAYIP GÜNCELLEME (LOST UPDATE)!]");
            }
            if (i < sections.size() - 1) {
                summary.append("\n");
            }
        }

        bottomSummaryLabel.setText(summary.toString());

        if (finished) {
            if (inconsistencyDetected) {
                statusHeaderLabel.setText("Tamamlandı: Yarış durumu tespit edildi! (Kontenjan aşımı / Kayıp güncelleme)");
                statusHeaderLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #D32F2F;");
            } else {
                statusHeaderLabel.setText("Tamamlandı: Tüm kontenjanlar ve sayaçlar %100 tutarlı.");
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

            titleLabel = new Label(sectionTitle + " (Kontenjan: " + quota + ")");
            titleLabel.setStyle("-fx-font-weight: bold;");

            progressBar = new ProgressBar(0.0);
            progressBar.setMaxWidth(Double.MAX_VALUE);
            progressBar.setPrefHeight(22);
            HBox.setHgrow(progressBar, Priority.ALWAYS);

            countBadgeLabel = new Label("0 / " + quota);
            countBadgeLabel.setMinWidth(240);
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

        void update(int reportedCount, int actualCount, int quota, boolean overQuota, boolean lostUpdate) {
            int displayMax = Math.max(reportedCount, actualCount);
            double progress = quota == 0 ? 0.0 : Math.min(1.0, (double) displayMax / quota);
            progressBar.setProgress(progress);

            if (overQuota || lostUpdate) {
                progressBar.setStyle("-fx-accent: #D32F2F;");
                countBadgeLabel.setText(String.format("Sayaç: %d/%d (Gerçek: %d) !", reportedCount, quota, actualCount));
                countBadgeLabel.setStyle("-fx-font-family: monospace; -fx-font-weight: bold; -fx-text-fill: #D32F2F;");
            } else if (reportedCount == quota) {
                progressBar.setStyle("-fx-accent: #2E7D32;");
                countBadgeLabel.setText(String.format("%d / %d (DOLU)", reportedCount, quota));
                countBadgeLabel.setStyle("-fx-font-family: monospace; -fx-font-weight: bold; -fx-text-fill: #2E7D32;");
            } else {
                progressBar.setStyle("-fx-accent: #1976D2;");
                countBadgeLabel.setText(String.format("%d / %d", reportedCount, quota));
                countBadgeLabel.setStyle("-fx-font-family: monospace; -fx-font-weight: bold; -fx-text-fill: #333333;");
            }
        }
    }
}
