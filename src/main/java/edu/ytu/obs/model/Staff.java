package edu.ytu.obs.model;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML stub & boilerplate generated
public class Staff extends User {
    private String title;

    public Staff(String id, String name, String surname, String password, String title) {
        super(id, name, surname, password);
        this.title = title;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }
}
