package edu.ytu.obs.model;

import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Objects;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML stub & boilerplate generated
// AI: Claude Code (Sonnet 5.5, Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — LocalTime start/end (Berrak's decision), start-before-end validation, overlapsWith (back-to-back slots do not overlap), toString and parse
// AI: Claude Code (Sonnet 5.5) — reviewed by Berrak Başak, 22.12.2026 — Corrected after review: null day and null times are rejected with IllegalArgumentException
// AI: Claude Code (Sonnet 5.6) — reviewed by Berrak Başak, 22.12.2026 — Corrected after review: setters removed; a time slot cannot change after it is added to a section
// AI: Claude Code (Opus 5.6) — reviewed by Berrak Başak, 22.12.2026 — parse accepts lower-case days and extra spaces; clearer errors
public class TimeSlot {
    // AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — Corrected after review: lessons must lie within 08:00-18:00, the range the timetable screen shows
    public static final LocalTime EARLIEST_START = LocalTime.of(8, 0);
    public static final LocalTime LATEST_END = LocalTime.of(18, 0);

    private final DayOfWeek day;
    private final LocalTime startHour;
    private final LocalTime endHour;

    public TimeSlot(DayOfWeek day, LocalTime startHour, LocalTime endHour) {
        requireDay(day);
        validate(startHour, endHour);
        this.day = day;
        this.startHour = startHour;
        this.endHour = endHour;
    }

    private static void validate(LocalTime start, LocalTime end) {
        if (start == null || end == null) {
            throw new IllegalArgumentException("startHour and endHour must not be null");
        }
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException(
                    "startHour must be before endHour: " + start + " - " + end);
        }
        if (start.isBefore(EARLIEST_START) || end.isAfter(LATEST_END)) {
            throw new IllegalArgumentException("time slot must lie within "
                    + EARLIEST_START + "-" + LATEST_END + ": " + start + " - " + end);
        }
    }

    private static void requireDay(DayOfWeek day) {
        if (day == null) {
            throw new IllegalArgumentException("day must not be null");
        }
    }

    public DayOfWeek getDay() {
        return day;
    }

    public LocalTime getStartHour() {
        return startHour;
    }

    public LocalTime getEndHour() {
        return endHour;
    }

    public boolean overlapsWith(TimeSlot other) {
        if (day != other.day) {
            return false;
        }
        return startHour.isBefore(other.endHour) && other.startHour.isBefore(endHour);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TimeSlot timeSlot)) return false;
        return Objects.equals(startHour, timeSlot.startHour)
                && Objects.equals(endHour, timeSlot.endHour)
                && day == timeSlot.day;
    }

    @Override
    public int hashCode() {
        return Objects.hash(day, startHour, endHour);
    }

    @Override
    public String toString() {
        return day + " " + startHour + "-" + endHour;
    }

    // Reverse of toString: "MON 09:00-11:00". Bad text throws IllegalArgumentException.
    public static TimeSlot parse(String text) {
        String[] dayAndTimes = text == null ? new String[0] : text.trim().split("\\s+");
        String[] times = dayAndTimes.length == 2 ? dayAndTimes[1].split("-") : new String[0];
        if (times.length != 2) {
            throw new IllegalArgumentException("time slot must look like MON 09:00-11:00: " + text);
        }
        DayOfWeek day;
        try {
            day = DayOfWeek.valueOf(dayAndTimes[0].toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("day must be MON, TUE, WED, THU or FRI: " + text, e);
        }
        try {
            return new TimeSlot(day, LocalTime.parse(times[0]), LocalTime.parse(times[1]));
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("times must look like 09:00-11:00: " + text, e);
        }
    }
}
