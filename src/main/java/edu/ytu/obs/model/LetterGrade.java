package edu.ytu.obs.model;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 19.12.2026 — No corrections after review; passing threshold verified at DC and above (>= 1.5)
public enum LetterGrade {
    AA(4.0),
    BA(3.5),
    BB(3.0),
    CB(2.5),
    CC(2.0),
    DC(1.5),
    DD(1.0),
    FD(0.5),
    FF(0.0);

    private final double coefficient;

    LetterGrade(double coefficient) {
        this.coefficient = coefficient;
    }

    public double getCoefficient() {
        return coefficient;
    }

    /**
     * Returns true if the grade is considered passing (DC and above).
     */
    public boolean isPassing() {
        return this.coefficient >= DC.coefficient;
    }
}
