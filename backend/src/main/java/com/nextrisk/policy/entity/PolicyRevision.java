package com.nextrisk.policy.entity;

import com.nextrisk.policy.PolicyEnums.VersionBumpType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "policy_revisions")
public class PolicyRevision {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "policy_id", nullable = false)
    private GovernancePolicy policy;

    @Column(nullable = false, length = 16)
    private String version;

    @Column(name = "revision_date", nullable = false)
    private LocalDate revisionDate;

    @Column(name = "changelog_note", nullable = false, length = 500)
    private String changelogNote;

    @Enumerated(EnumType.STRING)
    @Column(name = "bump_type", nullable = false, length = 16)
    private VersionBumpType bumpType = VersionBumpType.MINOR;

    @Column(name = "published_by", length = 160)
    private String publishedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public GovernancePolicy getPolicy() { return policy; }
    public void setPolicy(GovernancePolicy policy) { this.policy = policy; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public LocalDate getRevisionDate() { return revisionDate; }
    public void setRevisionDate(LocalDate revisionDate) { this.revisionDate = revisionDate; }
    public String getChangelogNote() { return changelogNote; }
    public void setChangelogNote(String changelogNote) { this.changelogNote = changelogNote; }
    public VersionBumpType getBumpType() { return bumpType; }
    public void setBumpType(VersionBumpType bumpType) { this.bumpType = bumpType; }
    public String getPublishedBy() { return publishedBy; }
    public void setPublishedBy(String publishedBy) { this.publishedBy = publishedBy; }
    public Instant getCreatedAt() { return createdAt; }
}
