package edu.ytu.obs;

import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.LetterGrade;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — Initial JUnit 5 setup verification test
class ProjectSetupTest {

    @Test
    void verifyModelStubsAndJUnitSetup() {
        Course oop = new Course("BLM2012", "Object Oriented Programming", 4, 2);
        assertEquals("BLM2012", oop.getCourseCode());
        assertEquals(4.0, LetterGrade.AA.getCoefficient());
    }
}
