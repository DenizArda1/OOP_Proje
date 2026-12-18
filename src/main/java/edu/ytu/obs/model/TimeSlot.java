package edu.ytu.obs.model;

import java.time.LocalTime;
import java.time.LocalTime;
import java.util.Objects;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML stub & boilerplate generated
// AI: Claude Code (Sonnet 5.5) — reviewed by Berrak Başak, 18.12.2026 — No corrections after review; changed startHour/endHour from int to LocalTime (design decision by Berrak Başak), implemented overlapsWith (same day, half-open interval: back-to-back slots do not overlap), added start-before-end validation (IllegalArgumentException) and toString
public class TimeSlot {
    private DayOfWeek day;
    private LocalTime startHour;
    private LocalTime endHour;

    public TimeSlot(DayOfWeek day, LocalTime startHour, LocalTime endHour) {
        validate(startHour, endHour);
        this.day = day;
        this.startHour = startHour;
        this.endHour = endHour;
    }

    private static void validate(LocalTime start, LocalTime end) {
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException(
                    "startHour must be before endHour: " + start + " - " + end);
        }
    }

    public DayOfWeek getDay() {
        return day;
    }

    public void setDay(DayOfWeek day) {
        this.day = day;
    }

    public LocalTime getStartHour() {
        return startHour;
    }

    public void setStartHour(LocalTime startHour) {
        validate(startHour, this.endHour);
        this.startHour = startHour;
    }

    public LocalTime getEndHour() {
        return endHour;
    }

    public void setEndHour(LocalTime endHour) {
        validate(this.startHour, endHour);
        this.endHour = endHour;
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
}
