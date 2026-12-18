package edu.ytu.obs.exception;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — Custom exception for unregistered/non-existent sections
public class SectionNotFoundException extends EnrollmentException {
    public SectionNotFoundException(String message) {
        super(message);
    }
}
