package edu.ytu.obs.rule;

import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Student;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML interface stub generated
public interface EnrollmentRule {
    void validate(Student student, Section section);
}
