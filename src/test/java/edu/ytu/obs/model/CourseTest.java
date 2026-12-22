package edu.ytu.obs.model;

import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import java.time.Duration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// AI: Claude Code (Sonnet 5.5) — reviewed by Berrak Başak, 19.12.2026 — Wrote Course tests for the cases selected by Berrak Başak: read-only prerequisites, null/copy in setPrerequisites, credits (negative/zero/positive), self/direct/indirect cycles, acyclic diamond
// AI: Claude Code (Sonnet 5.6) — reviewed by Berrak Başak, 22.12.2026 — blank title and target year range tests
// AI: Claude Code (Opus 5.6) — reviewed by Berrak Başak, 22.12.2026 — two-thread tests for prerequisite cycles and lost additions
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

    // Two threads adding A -> B and B -> A at the same time could both pass the cycle check.
    @Test
    void addPrerequisite_oppositeAddsFromTwoThreads_neverCreateCycle() throws InterruptedException {
        assertNeverBroken(() -> {
            Course a = course("A");
            Course b = course("B");
            return new Race(() -> a.addPrerequisite(b), () -> b.addPrerequisite(a), () -> exactlyOneRequires(a, b));
        });
    }

    @Test
    void setPrerequisites_oppositeSetsFromTwoThreads_neverCreateCycle() throws InterruptedException {
        assertNeverBroken(() -> {
            Course a = course("A");
            Course b = course("B");
            return new Race(() -> a.setPrerequisites(List.of(b)), () -> b.setPrerequisites(List.of(a)),
                    () -> exactlyOneRequires(a, b));
        });
    }

    // Both threads could copy the same old list, so the later write erased the other addition.
    @Test
    void addPrerequisite_twoAddsToSameCourse_keepBoth() throws InterruptedException {
        assertNeverBroken(() -> {
            Course a = course("A");
            Course b = course("B");
            Course c = course("C");
            return new Race(() -> a.addPrerequisite(b), () -> a.addPrerequisite(c),
                    () -> a.getPrerequisites().size() == 2);
        });
    }

    private static boolean exactlyOneRequires(Course a, Course b) {
        return a.getPrerequisites().contains(b) != b.getPrerequisites().contains(a);
    }

    // Two actions to run at the same time, and what must hold afterwards.
    private record Race(Runnable left, Runnable right, BooleanSupplier holds) {
    }

    // The bad timing is rare, so the race is repeated many times with new courses.
    private static void assertNeverBroken(Supplier<Race> newRace) throws InterruptedException {
        int trials = 200_000;
        AtomicReference<Race> current = new AtomicReference<>();
        AtomicReference<Throwable> unexpected = new AtomicReference<>();
        AtomicInteger ready = new AtomicInteger();
        AtomicInteger finished = new AtomicInteger();
        Thread other = new Thread(() -> {
            for (int i = 1; i <= trials; i++) {
                meet(ready, i);
                attempt(current.get().right(), unexpected);
                meet(finished, i);
            }
        });
        other.setDaemon(true);
        other.start();
        int broken = 0;
        for (int i = 1; i <= trials; i++) {
            Race race = newRace.get();
            current.set(race);
            meet(ready, i);
            attempt(race.left(), unexpected);
            meet(finished, i);
            if (!race.holds().getAsBoolean()) {
                broken++;
            }
        }
        other.join();
        assertNull(unexpected.get());
        assertEquals(0, broken, "broken results in " + trials + " trials");
    }

    // Returns once both threads have arrived in this round.
    private static void meet(AtomicInteger arrivals, int round) {
        arrivals.incrementAndGet();
        while (arrivals.get() < 2 * round) {
            Thread.yield();
        }
    }

    // A rejected cycle is a normal outcome; anything else is reported by the test.
    private static void attempt(Runnable action, AtomicReference<Throwable> unexpected) {
        try {
            action.run();
        } catch (IllegalArgumentException rejected) {
            // Expected for one of the two threads.
        } catch (RuntimeException | Error e) {
            unexpected.compareAndSet(null, e);
        }
    }

    // AI: Claude Code (Opus 5.6) — reviewed by Berrak Başak, 22.12.2026 — Added the tests below
    @Test
    void credits_above30_throwsInSetterAndConstructor() {
        Course course = new Course("X1", "Title", Course.MAX_CREDITS, 1);
        assertThrows(IllegalArgumentException.class, () -> course.setCredits(31));
        assertThrows(IllegalArgumentException.class, () -> new Course("X2", "Title", Integer.MAX_VALUE, 1));
        assertEquals(30, course.getCredits());
    }

    @Test
    void removePrerequisite_removesIt_andUnknownOneThrows() {
        Course a = new Course("A", "Title", 3, 1);
        Course b = new Course("B", "Title", 3, 1);
        a.addPrerequisite(b);

        a.removePrerequisite(b);

        assertTrue(a.getPrerequisites().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> a.removePrerequisite(b));
        b.addPrerequisite(a); // no longer a cycle
    }

    // Two courses per layer, each needing both courses below: the search took twice as long with every layer.
    @Test
    void addPrerequisite_deepLayeredNetwork_isCheckedQuickly() {
        List<Course> below = List.of();
        for (int i = 0; i < 60; i++) {
            Course x = new Course("X" + i, "Title", 3, 1);
            Course y = new Course("Y" + i, "Title", 3, 1);
            x.setPrerequisites(below);
            y.setPrerequisites(below);
            below = List.of(x, y);
        }
        Course top = new Course("TOP", "Title", 3, 1);
        Course last = below.get(0);

        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> top.addPrerequisite(last));
    }
}
