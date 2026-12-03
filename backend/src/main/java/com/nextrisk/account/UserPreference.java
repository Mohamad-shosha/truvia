package com.nextrisk.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** A user's saved settings as a JSON document (see {@link Preferences}). */
@Entity
@Table(name = "user_preferences")
public class UserPreference {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String settings;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UserPreference() {
    }

    public UserPreference(Long userId) {
        this.userId = userId;
    }

    public Long getUserId() { return userId; }
    public String getSettings() { return settings; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void update(String settings, Instant now) {
        this.settings = settings;
        this.updatedAt = now;
    }
}
