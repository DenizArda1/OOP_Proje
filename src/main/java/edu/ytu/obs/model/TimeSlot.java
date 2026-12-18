package edu.ytu.obs.model;

import java.util.Objects;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML stub & boilerplate generated
public class TimeSlot {
    private DayOfWeek day;
    private int startHour;
    private int endHour;

    public TimeSlot(DayOfWeek day, int startHour, int endHour) {
        this.day = day;
        this.startHour = startHour;
        this.endHour = endHour;
    }

    public DayOfWeek getDay() {
        return day;
    }

    public void setDay(DayOfWeek day) {
        this.day = day;
    }

    public int getStartHour() {
        return startHour;
    }

    public void setStartHour(int startHour) {
        this.startHour = startHour;
    }

    public int getEndHour() {
        return endHour;
    }

    public void setEndHour(int endHour) {
        this.endHour = endHour;
    }

    public boolean overlapsWith(TimeSlot other) {
        throw new UnsupportedOperationException("TODO (Kisi 2): Check time overlap");
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TimeSlot timeSlot)) return false;
        return startHour == timeSlot.startHour
                && endHour == timeSlot.endHour
                && day == timeSlot.day;
    }

    @Override
    public int hashCode() {
        return Objects.hash(day, startHour, endHour);
    }
}
