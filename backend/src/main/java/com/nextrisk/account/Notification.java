package com.nextrisk.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** One entry of a user's in-app notification inbox. */
@Entity
@Table(name = "notifications")
public class Notification {

    public static final String CRITICAL_RISK = "CRITICAL_RISK";
    public static final String SUPPORT = "SUPPORT";
    public static final String ACCOUNT = "ACCOUNT";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 30)
    private String category;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(length = 400)
    private String body;

    @Column(length = 40)
    private String tag;

    @Column(length = 200)
    private String link;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "read_at")
    private Instant readAt;

    protected Notification() {
    }

    public Notification(Long userId, String category, String title, String body, String tag, String link, Instant now) {
        this.userId = userId;
        this.category = category;
        this.title = cut(title, 160);
        this.body = cut(body, 400);
        this.tag = cut(tag, 40);
        this.link = cut(link, 200);
        this.createdAt = now;
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getCategory() { return category; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public String getTag() { return tag; }
    public String getLink() { return link; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReadAt() { return readAt; }

    public void markRead(Instant now) {
        if (readAt == null) {
            readAt = now;
        }
    }
}
