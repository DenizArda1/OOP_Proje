package edu.ytu.obs.exception;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — Custom exception for full section quota enforcement
public class QuotaExceededException extends EnrollmentException {
    public QuotaExceededException(String message) {
        super(message);
    }
}
