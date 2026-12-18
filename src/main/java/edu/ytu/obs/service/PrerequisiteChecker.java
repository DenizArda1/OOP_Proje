package edu.ytu.obs.service;

import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Student;
import edu.ytu.obs.rule.EnrollmentRule;

import java.util.ArrayList;
import java.util.List;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML service stub generated
public class PrerequisiteChecker {
    private final List<EnrollmentRule> rules;

    public PrerequisiteChecker(List<EnrollmentRule> rules) {
        this.rules = new ArrayList<>(rules);
    }

    public List<EnrollmentRule> getRules() {
        return rules;
    }

    public void checkEligibility(Student student, Section section) {
        throw new UnsupportedOperationException("TODO (Kisi 1): Run polymorphic enrollment rules");
    }
}
