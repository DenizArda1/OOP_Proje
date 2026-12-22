package edu.ytu.obs.service;

import java.time.Duration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — PasswordHasher test selected by Berrak Başak
// AI: Claude Code (Sonnet 5.5) — reviewed by Berrak Başak, 22.12.2026 — iteration count limit test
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

    // matches() used the iteration count stored in the file, so a tampered
    // value such as Integer.MAX_VALUE froze the login screen. Out-of-range counts must be rejected at once.
    @Test
    void matches_absurdIterationCount_returnsFalseQuickly() {
        String good = PasswordHasher.hash("1234");
        String[] parts = good.split("\\$");
        String tampered = parts[0] + "$" + Integer.MAX_VALUE + "$" + parts[2] + "$" + parts[3];
        assertTimeoutPreemptively(Duration.ofSeconds(2), () -> assertFalse(PasswordHasher.matches("1234", tampered)));
        String zero = parts[0] + "$0$" + parts[2] + "$" + parts[3];
        assertFalse(PasswordHasher.matches("1234", zero));
        assertTrue(PasswordHasher.matches("1234", good));
    }
}
