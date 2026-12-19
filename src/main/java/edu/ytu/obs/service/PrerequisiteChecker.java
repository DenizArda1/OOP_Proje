package edu.ytu.obs.service;

import edu.ytu.obs.exception.EnrollmentException;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Student;
import edu.ytu.obs.rule.CreditLimitRule;
import edu.ytu.obs.rule.EnrollmentRule;
import edu.ytu.obs.rule.PrerequisiteCourseRule;
import edu.ytu.obs.rule.RegistrationPeriodRule;
import edu.ytu.obs.rule.YearRule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 19.12.2026 — No corrections after review; verified polymorphicEnrollmentRule evaluation order
public class PrerequisiteChecker {
    private final List<EnrollmentRule> rules;

    /**
     * Creates a PrerequisiteChecker configured with the standard project rules:
     * RegistrationPeriodRule, PrerequisiteCourseRule, CreditLimitRule (28), and YearRule.
     */
    public PrerequisiteChecker() {
        this(List.of(
                new RegistrationPeriodRule(),
                new PrerequisiteCourseRule(),
                new CreditLimitRule(CreditLimitRule.DEFAULT_MAX_CREDITS),
                new YearRule()
        ));
    }

    public PrerequisiteChecker(List<EnrollmentRule> rules) {
        Objects.requireNonNull(rules, "rules cannot be null");
        this.rules = new ArrayList<>(rules);
    }

    public List<EnrollmentRule> getRules() {
        return Collections.unmodifiableList(rules);
    }

    /**
     * Validates all configured rules polymorphically. Throws EnrollmentException if any rule fails.
     */
    public void checkEligibility(Student student, Section section) {
        Objects.requireNonNull(student, "student cannot be null");
        Objects.requireNonNull(section, "section cannot be null");
        for (EnrollmentRule rule : rules) {
            rule.validate(student, section);
        }
    }

    /**
     * Returns true if the student satisfies all eligibility rules for the given section, false otherwise.
     */
    public boolean isEligible(Student student, Section section) {
        try {
            checkEligibility(student, section);
            return true;
        } catch (EnrollmentException ex) {
            return false;
        }
    }
}
