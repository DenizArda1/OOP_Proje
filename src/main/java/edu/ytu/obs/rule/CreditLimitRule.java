package edu.ytu.obs.rule;

import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Student;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML rule stub generated
public class CreditLimitRule implements EnrollmentRule {
    private final int maxCredits;

    public CreditLimitRule(int maxCredits) {
        this.maxCredits = maxCredits;
    }

    public int getMaxCredits() {
        return maxCredits;
    }

    @Override
    public void validate(Student student, Section section) {
        throw new UnsupportedOperationException("TODO (Kisi 1): Validate student credit limit");
    }
}
