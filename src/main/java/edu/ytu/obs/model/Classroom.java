package edu.ytu.obs.model;

import java.util.Objects;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML stub & boilerplate generated
// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 19.12.2026 — volatile capacity; equals/hashCode compare roomId and building
public class Classroom {
    private String roomId;
    // volatile: read without a lock; change it only through SectionManager under the persistence write lock
    private volatile int capacity;
    private String building;

    public Classroom(String roomId, int capacity, String building) {
        this.roomId = roomId;
        this.capacity = capacity;
        this.building = building;
    }

    public String getRoomId() {
        return roomId;
    }

    public void setRoomId(String roomId) {
        this.roomId = roomId;
    }

    public int getCapacity() {
        return capacity;
    }

    public void setCapacity(int capacity) {
        this.capacity = capacity;
    }

    public String getBuilding() {
        return building;
    }

    public void setBuilding(String building) {
        this.building = building;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Classroom classroom)) return false;
        return Objects.equals(roomId, classroom.roomId) && Objects.equals(building, classroom.building);
    }

    @Override
    public int hashCode() {
        return Objects.hash(roomId, building);
    }
}
