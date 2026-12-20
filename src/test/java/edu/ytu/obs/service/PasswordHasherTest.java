package edu.ytu.obs.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — PasswordHasher test selected by Berrak Başak
class PasswordHasherTest {

    @Test
    void hash_matchesOnlyTheRightPassword_andUsesARandomSalt() {
        String stored = PasswordHasher.hash("1234");

        assertTrue(PasswordHasher.matches("1234", stored));
        assertFalse(PasswordHasher.matches("12345", stored));
        assertFalse(stored.contains("1234$"));
        assertNotEquals(stored, PasswordHasher.hash("1234"));
        assertFalse(PasswordHasher.matches("1234", "1234"));
    }
}
