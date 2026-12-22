package edu.ytu.obs.model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// AI: Claude Code (Sonnet 5.5) — reviewed by Berrak Başak, 19.12.2026 — Wrote Course tests for the cases selected by Berrak Başak: read-only prerequisites, null/copy in setPrerequisites, credits (negative/zero/positive), self/direct/indirect cycles, acyclic diamond
// AI: Claude Code (Sonnet 5.6) — reviewed by Berrak Başak, 22.12.2026 — blank title and target year range tests
class CourseTest {

    private static Course course(String code) {
        return new Course(code, "Title " + code, 3, 1);
    }

    @Test
    void getPrerequisites_returnedListIsReadOnly() {
        Course a = course("A");
        assertThrows(UnsupportedOperationException.class,
                () -> a.getPrerequisites().add(course("B")));
    }

    @Test
    void setPrerequisites_null_throws() {
        assertThrows(IllegalArgumentException.class, () -> course("A").setPrerequisites(null));
    }

    @Test
    void setPrerequisites_copiesTheGivenList() {
        Course a = course("A");
        List<Course> source = new ArrayList<>(List.of(course("B")));
        a.setPrerequisites(source);
        source.add(course("C"));
        assertEquals(1, a.getPrerequisites().size());
    }

    @Test
    void credits_negative_throwsInSetterAndConstructor() {
        assertThrows(IllegalArgumentException.class, () -> course("A").setCredits(-1));
        assertThrows(IllegalArgumentException.class, () -> new Course("A", "T", -1, 1));
    }

    @Test
    void credits_zeroAndPositive_areAccepted() {
        Course a = course("A");
        assertDoesNotThrow(() -> a.setCredits(0));
        assertEquals(0, a.getCredits());
        assertDoesNotThrow(() -> a.setCredits(4));
        assertEquals(4, a.getCredits());
        assertEquals(0, new Course("TUR1", "Revolution History", 0, 1).getCredits());
    }

    @Test
    void addPrerequisite_itself_throws() {
        Course a = course("A");
        assertThrows(IllegalArgumentException.class, () -> a.addPrerequisite(a));
    }

    @Test
    void addPrerequisite_directCycle_throws() {
        Course a = course("A");
        Course b = course("B");
        a.addPrerequisite(b);
        assertThrows(IllegalArgumentException.class, () -> b.addPrerequisite(a));
    }

    @Test
    void addPrerequisite_indirectCycle_throws() {
        Course a = course("A");
        Course b = course("B");
        Course c = course("C");
        a.addPrerequisite(b);
        b.addPrerequisite(c);
        assertThrows(IllegalArgumentException.class, () -> c.addPrerequisite(a));
    }

    @Test
    void addPrerequisite_acyclicDiamond_isAccepted() {
        Course a = course("A");
        Course b = course("B");
        Course c = course("C");
        a.addPrerequisite(b);
        a.addPrerequisite(c);
        b.addPrerequisite(c);
        assertTrue(a.getPrerequisites().containsAll(List.of(b, c)));
        assertEquals(List.of(c), b.getPrerequisites());
    }

    // A blank title and a target year outside 1..4 were accepted.
    @Test
    void course_blankTitleOrBadTargetYear_throws() {
        assertThrows(IllegalArgumentException.class, () -> new Course("A1", " ", 3, 2));
        assertThrows(IllegalArgumentException.class, () -> new Course("A1", "T", 3, 0));
        assertThrows(IllegalArgumentException.class, () -> new Course("A1", "T", 3, 5));
    }
}
