package edu.ytu.obs.model;

import java.util.Objects;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML stub & boilerplate generated
// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 19.12.2026 — volatile capacity; equals/hashCode compare roomId and building
// AI: Claude Code (Sonnet 5.5) — reviewed by Berrak Başak, 22.12.2026 — Corrected after review: the constructor rejects a negative capacity
// AI: Claude Code (Sonnet 5.6) — reviewed by Berrak Başak, 22.12.2026 — Corrected after review: room id and building trimmed and compared ignoring case
// AI: Claude Code (Opus 5.6) — reviewed by Berrak Başak, 22.12.2026 — setCapacity rejects negative values
public class Classroom {
    private String roomId;
    // volatile: read without a lock; change it only through SectionManager under the persistence write lock
    private volatile int capacity;
    private String building;

    public Classroom(String roomId, int capacity, String building) {
        validateCapacity(capacity);
        this.roomId = Keys.clean(roomId);
        this.capacity = capacity;
        this.building = Keys.clean(building);
    }

    public String getRoomId() {
        return roomId;
    }

    public void setRoomId(String roomId) {
        this.roomId = Keys.clean(roomId);
    }

    public int getCapacity() {
        return capacity;
    }

    public void setCapacity(int capacity) {
        validateCapacity(capacity);
        this.capacity = capacity;
    }

    private static void validateCapacity(int capacity) {
        if (capacity < 0) {
            throw new IllegalArgumentException("capacity must not be negative: " + capacity);
        }
    }

    public String getBuilding() {
        return building;
    }

    public void setBuilding(String building) {
        this.building = Keys.clean(building);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Classroom classroom)) return false;
        return Keys.same(roomId, classroom.roomId) && Keys.same(building, classroom.building);
    }

    @Override
    public int hashCode() {
        return Objects.hash(Keys.fold(roomId), Keys.fold(building));
    }
}
