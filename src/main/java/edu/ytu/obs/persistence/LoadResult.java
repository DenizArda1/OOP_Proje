package edu.ytu.obs.persistence;

// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — result of loadAll: rejected row count and whether initial data was created
// AI: Claude Code (Opus 5.6) — reviewed by Berrak Başak, 22.12.2026 — Added defaultAdminAdded
// rejectedRows > 0: those rows (or whole files) were left out and are listed in rejected.csv in the data folder.
// defaultAdminAdded: no staff account was loaded, so the initial admin account was put in.
public record LoadResult(int rejectedRows, boolean initialDataCreated, boolean defaultAdminAdded) {
}
