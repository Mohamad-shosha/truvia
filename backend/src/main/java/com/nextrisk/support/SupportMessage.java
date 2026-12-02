package com.nextrisk.support;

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

/** One message in a ticket thread. `staff` marks replies from the support team (administrators). */
@Entity
@Table(name = "support_messages")
public class SupportMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false)
    private SupportTicket ticket;

    @Column(name = "author_id")
    private Long authorId;

    @Column(name = "author_name", nullable = false, length = 120)
    private String authorName;

    @Column(nullable = false)
    private boolean staff;

    @Column(nullable = false, length = 5000)
    private String body;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SupportMessage() {
    }

    public SupportMessage(SupportTicket ticket, Long authorId, String authorName, boolean staff, String body, Instant now) {
        this.ticket = ticket;
        this.authorId = authorId;
        this.authorName = authorName;
        this.staff = staff;
        this.body = body;
        this.createdAt = now;
    }

    public Long getId() { return id; }
    public SupportTicket getTicket() { return ticket; }
    public Long getAuthorId() { return authorId; }
    public String getAuthorName() { return authorName; }
    public boolean isStaff() { return staff; }
    public String getBody() { return body; }
    public Instant getCreatedAt() { return createdAt; }
}
