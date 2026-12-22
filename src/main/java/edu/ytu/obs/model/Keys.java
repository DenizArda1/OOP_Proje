package edu.ytu.obs.model;

// AI: Claude Code (Sonnet 5.6) — reviewed by Berrak Başak, 22.12.2026 — one comparison rule for course codes, section ids and classrooms
// Keys ignore outer spaces and letter case but are stored as typed.
public final class Keys {
    private Keys() {
    }

    public static String clean(String key) {
        return key == null ? null : key.strip();
    }

    // The form used as a map key or hash. Character by character, so it does not depend on the computer's language.
    public static String fold(String key) {
        if (key == null) {
            return null;
        }
        StringBuilder folded = new StringBuilder();
        for (char c : key.strip().toCharArray()) {
            folded.append(Character.toLowerCase(Character.toUpperCase(c)));
        }
        return folded.toString();
    }

    public static boolean same(String a, String b) {
        return a == null || b == null ? a == b : fold(a).equals(fold(b));
    }
}
