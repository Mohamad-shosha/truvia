package com.nextrisk.evidence.entity;

import com.nextrisk.evidence.EvidenceRepoEnums.CollectionCadence;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "evidence_collection_schedules")
public class EvidenceCollectionSchedule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "schedule_code", unique = true, length = 30)
    private String scheduleCode;

    @Column(name = "artifact_title", nullable = false, length = 220)
    private String artifactTitle;

    @Column(name = "linked_evidence_code", length = 30)
    private String linkedEvidenceCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CollectionCadence cadence = CollectionCadence.QUARTERLY;

    @Column(name = "controls_covered", nullable = false, length = 300)
    private String controlsCovered;

    @Column(name = "collection_source", nullable = false, length = 160)
    private String collectionSource;

    @Column(name = "next_due_date", nullable = false)
    private LocalDate nextDueDate;

    @Column(name = "last_collected_at")
    private Instant lastCollectedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Long getId() { return id; }
    public String getScheduleCode() { return scheduleCode; }
    public void setScheduleCode(String scheduleCode) { this.scheduleCode = scheduleCode; }
    public String getArtifactTitle() { return artifactTitle; }
    public void setArtifactTitle(String artifactTitle) { this.artifactTitle = artifactTitle; }
    public String getLinkedEvidenceCode() { return linkedEvidenceCode; }
    public void setLinkedEvidenceCode(String linkedEvidenceCode) { this.linkedEvidenceCode = linkedEvidenceCode; }
    public CollectionCadence getCadence() { return cadence; }
    public void setCadence(CollectionCadence cadence) { this.cadence = cadence; }
    public String getControlsCovered() { return controlsCovered; }
    public void setControlsCovered(String controlsCovered) { this.controlsCovered = controlsCovered; }
    public String getCollectionSource() { return collectionSource; }
    public void setCollectionSource(String collectionSource) { this.collectionSource = collectionSource; }
    public LocalDate getNextDueDate() { return nextDueDate; }
    public void setNextDueDate(LocalDate nextDueDate) { this.nextDueDate = nextDueDate; }
    public Instant getLastCollectedAt() { return lastCollectedAt; }
    public void setLastCollectedAt(Instant lastCollectedAt) { this.lastCollectedAt = lastCollectedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
