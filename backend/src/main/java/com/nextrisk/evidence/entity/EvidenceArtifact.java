package com.nextrisk.evidence.entity;

import com.nextrisk.evidence.EvidenceRepoEnums.AiCheckStatus;
import com.nextrisk.evidence.EvidenceRepoEnums.CollectionMethod;
import com.nextrisk.evidence.EvidenceRepoEnums.FileType;
import com.nextrisk.evidence.EvidenceRepoEnums.FrameworkScope;
import com.nextrisk.evidence.EvidenceRepoEnums.ReviewStatus;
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
@Table(name = "evidence_artifacts")
public class EvidenceArtifact {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evidence_code", unique = true, length = 30)
    private String evidenceCode;

    @Column(nullable = false, length = 220)
    private String title;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Enumerated(EnumType.STRING)
    @Column(name = "file_type", nullable = false, length = 30)
    private FileType fileType = FileType.PDF_DOCUMENT;

    @Column(name = "file_size_label", nullable = false, length = 40)
    private String fileSizeLabel = "1.2 MB";

    @Column(name = "version_label", nullable = false, length = 20)
    private String versionLabel = "v1.0";

    @Column(name = "sha256_hash", nullable = false, length = 64)
    private String sha256Hash;

    @Enumerated(EnumType.STRING)
    @Column(name = "framework_scope", nullable = false, length = 30)
    private FrameworkScope frameworkScope = FrameworkScope.BOTH_ISO_PCI;

    @Enumerated(EnumType.STRING)
    @Column(name = "collection_method", nullable = false, length = 20)
    private CollectionMethod collectionMethod = CollectionMethod.MANUAL;

    @Column(name = "linked_controls", length = 400)
    private String linkedControls;

    @Column(name = "linked_asset", length = 160)
    private String linkedAsset;

    @Column(name = "linked_service", length = 160)
    private String linkedService;

    @Column(name = "linked_risks", length = 200)
    private String linkedRisks;

    @Column(nullable = false, length = 120)
    private String owner;

    @Enumerated(EnumType.STRING)
    @Column(name = "ai_check_status", nullable = false, length = 20)
    private AiCheckStatus aiCheckStatus = AiCheckStatus.VERIFIED;

    @Column(name = "ai_confidence_pct", nullable = false)
    private int aiConfidencePct = 92;

    @Column(name = "ai_finding_summary", length = 600)
    private String aiFindingSummary;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 30)
    private ReviewStatus reviewStatus = ReviewStatus.PENDING_REVIEW;

    @Column(name = "reviewer_notes", length = 1500)
    private String reviewerNotes;

    @Column(name = "linked_cap_code", length = 40)
    private String linkedCapCode;

    @Column(name = "uploaded_date", nullable = false)
    private LocalDate uploadedDate;

    @Column(name = "valid_until", nullable = false)
    private LocalDate validUntil;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Long getId() { return id; }
    public String getEvidenceCode() { return evidenceCode; }
    public void setEvidenceCode(String evidenceCode) { this.evidenceCode = evidenceCode; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public FileType getFileType() { return fileType; }
    public void setFileType(FileType fileType) { this.fileType = fileType; }
    public String getFileSizeLabel() { return fileSizeLabel; }
    public void setFileSizeLabel(String fileSizeLabel) { this.fileSizeLabel = fileSizeLabel; }
    public String getVersionLabel() { return versionLabel; }
    public void setVersionLabel(String versionLabel) { this.versionLabel = versionLabel; }
    public String getSha256Hash() { return sha256Hash; }
    public void setSha256Hash(String sha256Hash) { this.sha256Hash = sha256Hash; }
    public FrameworkScope getFrameworkScope() { return frameworkScope; }
    public void setFrameworkScope(FrameworkScope frameworkScope) { this.frameworkScope = frameworkScope; }
    public CollectionMethod getCollectionMethod() { return collectionMethod; }
    public void setCollectionMethod(CollectionMethod collectionMethod) { this.collectionMethod = collectionMethod; }
    public String getLinkedControls() { return linkedControls; }
    public void setLinkedControls(String linkedControls) { this.linkedControls = linkedControls; }
    public String getLinkedAsset() { return linkedAsset; }
    public void setLinkedAsset(String linkedAsset) { this.linkedAsset = linkedAsset; }
    public String getLinkedService() { return linkedService; }
    public void setLinkedService(String linkedService) { this.linkedService = linkedService; }
    public String getLinkedRisks() { return linkedRisks; }
    public void setLinkedRisks(String linkedRisks) { this.linkedRisks = linkedRisks; }
    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }
    public AiCheckStatus getAiCheckStatus() { return aiCheckStatus; }
    public void setAiCheckStatus(AiCheckStatus aiCheckStatus) { this.aiCheckStatus = aiCheckStatus; }
    public int getAiConfidencePct() { return aiConfidencePct; }
    public void setAiConfidencePct(int aiConfidencePct) { this.aiConfidencePct = aiConfidencePct; }
    public String getAiFindingSummary() { return aiFindingSummary; }
    public void setAiFindingSummary(String aiFindingSummary) { this.aiFindingSummary = aiFindingSummary; }
    public ReviewStatus getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(ReviewStatus reviewStatus) { this.reviewStatus = reviewStatus; }
    public String getReviewerNotes() { return reviewerNotes; }
    public void setReviewerNotes(String reviewerNotes) { this.reviewerNotes = reviewerNotes; }
    public String getLinkedCapCode() { return linkedCapCode; }
    public void setLinkedCapCode(String linkedCapCode) { this.linkedCapCode = linkedCapCode; }
    public LocalDate getUploadedDate() { return uploadedDate; }
    public void setUploadedDate(LocalDate uploadedDate) { this.uploadedDate = uploadedDate; }
    public LocalDate getValidUntil() { return validUntil; }
    public void setValidUntil(LocalDate validUntil) { this.validUntil = validUntil; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
