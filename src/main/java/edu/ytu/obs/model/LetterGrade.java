package edu.ytu.obs.model;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML enum scaffolding generated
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

    public boolean isPassing() {
        throw new UnsupportedOperationException("TODO (Kisi 1): Define passing grade threshold");
    }
}
