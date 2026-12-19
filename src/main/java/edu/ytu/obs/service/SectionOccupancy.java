package edu.ytu.obs.service;

// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — section occupancy row
public record SectionOccupancy(String sectionId, String courseCode, int enrolled, int quota) {

    // A section with quota 0 has rate 0.
    public double rate() {
        return quota == 0 ? 0 : (double) enrolled / quota;
    }
}
