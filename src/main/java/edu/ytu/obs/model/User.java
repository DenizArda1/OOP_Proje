package edu.ytu.obs.model;

import java.util.Objects;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML stub & boilerplate generated
// AI: Claude Code (Opus 5.6) — reviewed by Berrak Başak, 22.12.2026 — Blank ids are rejected
public abstract class User {
    protected String id;
    protected String name;
    protected String surname;
    protected String password;

    protected User(String id, String name, String surname, String password) {
        this.id = requireId(id);
        this.name = name;
        this.surname = surname;
        this.password = password;
    }

    private static String requireId(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("user id must not be blank");
        }
        return id;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = requireId(id);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSurname() {
        return surname;
    }

    public void setSurname(String surname) {
        this.surname = surname;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        User user = (User) o;
        return Objects.equals(id, user.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
