package com.nextrisk.admin;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/** Explicit visibility of one sidebar module for one user. */
@Entity
@Table(name = "user_module_overrides")
public class ModuleOverride {

    @Embeddable
    public static class Key implements Serializable {
        @Column(name = "user_id")
        private Long userId;

        @Column(name = "module_key", length = 60)
        private String moduleKey;

        protected Key() {
        }

        public Key(Long userId, String moduleKey) {
            this.userId = userId;
            this.moduleKey = moduleKey;
        }

        public Long getUserId() { return userId; }
        public String getModuleKey() { return moduleKey; }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(userId, k.userId) && Objects.equals(moduleKey, k.moduleKey);
        }

        @Override
        public int hashCode() {
            return Objects.hash(userId, moduleKey);
        }
    }

    @EmbeddedId
    private Key id;

    @Column(nullable = false)
    private boolean enabled;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "updated_by", length = 120)
    private String updatedBy;

    protected ModuleOverride() {
    }

    public ModuleOverride(Key id) {
        this.id = id;
    }

    public void set(boolean enabled, Instant at, String by) {
        this.enabled = enabled;
        this.updatedAt = at;
        this.updatedBy = by;
    }

    public Key getId() { return id; }
    public boolean isEnabled() { return enabled; }
    public Instant getUpdatedAt() { return updatedAt; }
    public String getUpdatedBy() { return updatedBy; }
}
