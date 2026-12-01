package com.nextrisk.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;

/** One successful sign-in. Durable history for activity trends (refresh tokens are purged). */
@Entity
@Table(name = "login_events")
public class LoginEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "remember_me", nullable = false)
    private boolean rememberMe;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "family_id", length = 36)
    private String familyId;

    @Column(name = "last_active_at")
    private Instant lastActiveAt;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "user_agent", length = 400)
    private String userAgent;

    protected LoginEvent() {
    }

    public LoginEvent(User user, boolean rememberMe) {
        this.user = user;
        this.rememberMe = rememberMe;
    }

    public LoginEvent(User user, boolean rememberMe, String familyId, String ipAddress, String userAgent) {
        this(user, rememberMe);
        this.familyId = familyId;
        this.ipAddress = ipAddress;
        this.userAgent = userAgent == null ? null : userAgent.substring(0, Math.min(400, userAgent.length()));
        this.lastActiveAt = Instant.now();
    }

    public String getFamilyId() { return familyId; }
    public Instant getLastActiveAt() { return lastActiveAt; }
    public String getIpAddress() { return ipAddress; }
    public String getUserAgent() { return userAgent; }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public boolean isRememberMe() {
        return rememberMe;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public String toString() {
        return "LoginEvent[id=" + id + "]";
    }
}
