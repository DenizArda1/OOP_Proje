package edu.ytu.obs.service;

import edu.ytu.obs.persistence.DataStore;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML service stub generated
public class ReportGenerator {
    private final DataStore dataStore;

    public ReportGenerator(DataStore dataStore) {
        this.dataStore = dataStore;
    }

    public Thread generateReportAsync() {
        throw new UnsupportedOperationException("TODO (Kisi 2): Run occupancy & conflict report on separate thread");
    }
}
