package edu.ytu.obs.service;

// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — classroom weekly occupancy row
public record ClassroomOccupancy(String roomId, String building, int usedMinutes, int availableMinutes) {

    public double rate() {
        return availableMinutes == 0 ? 0 : (double) usedMinutes / availableMinutes;
    }
}
