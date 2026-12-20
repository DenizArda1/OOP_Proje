package edu.ytu.obs.persistence;

// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — result of loadAll: rejected row count and whether initial data was created
// rejectedRows > 0: those rows were left out and appended to rejected.csv in the data folder.
public record LoadResult(int rejectedRows, boolean initialDataCreated) {
}
