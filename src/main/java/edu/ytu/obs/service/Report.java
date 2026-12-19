package edu.ytu.obs.service;

import java.util.List;

// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — report result record with one part per semester and toText
// Immutable, so the report thread can hand it to the GUI thread without a lock.
public record Report(List<SemesterReport> semesters) {

    public Report {
        semesters = List.copyOf(semesters);
    }

    public String toText() {
        StringBuilder text = new StringBuilder();
        for (SemesterReport semester : semesters) {
            text.append(semester.toText());
        }
        if (semesters.isEmpty()) {
            text.append("No sections.\n");
        }
        return text.toString();
    }
}
