package edu.ytu.obs.model;

import java.time.LocalDate;
import java.util.Objects;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML stub & boilerplate generated
// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — volatile fields
public class Semester {
    // volatile: registration dates are changed by SectionManager and read without a lock by the registration rule
    private volatile String name;
    private volatile LocalDate registrationStart;
    private volatile LocalDate registrationEnd;

    public Semester(String name, LocalDate registrationStart, LocalDate registrationEnd) {
        this.name = name;
        this.registrationStart = registrationStart;
        this.registrationEnd = registrationEnd;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public LocalDate getRegistrationStart() {
        return registrationStart;
    }

    public void setRegistrationStart(LocalDate registrationStart) {
        this.registrationStart = registrationStart;
    }

    public LocalDate getRegistrationEnd() {
        return registrationEnd;
    }

    public void setRegistrationEnd(LocalDate registrationEnd) {
        this.registrationEnd = registrationEnd;
    }

    public boolean isRegistrationOpen() {
        LocalDate today = LocalDate.now();
        return registrationStart != null && registrationEnd != null
                && !today.isBefore(registrationStart)
                && !today.isAfter(registrationEnd);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Semester semester)) return false;
        return Objects.equals(name, semester.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name);
    }
}
