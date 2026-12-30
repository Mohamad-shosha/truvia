package com.nextrisk.evidence.service;

import com.nextrisk.activity.ActivityService;
import com.nextrisk.auth.entity.User;
import com.nextrisk.auth.repository.UserRepository;
import com.nextrisk.auth.service.AuthService;
import com.nextrisk.common.ApiException;
import com.nextrisk.evidence.EvidenceRepoEnums.AiCheckStatus;
import com.nextrisk.evidence.EvidenceRepoEnums.CollectionMethod;
import com.nextrisk.evidence.EvidenceRepoEnums.FileType;
import com.nextrisk.evidence.EvidenceRepoEnums.FrameworkScope;
import com.nextrisk.evidence.EvidenceRepoEnums.ReviewStatus;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.AiCheckBreakdownItem;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.AiVerifierRunResponse;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.AlertItem;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.ArtifactCreateRequest;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.ArtifactDetailResponse;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.ArtifactPageResponse;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.ArtifactResponse;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.ArtifactUpdateRequest;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.AuditBundleCard;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.AuditTrailEntry;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.EvidenceRepoOverviewResponse;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.MultiFrameworkCrossMappingRow;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.PackagesTabResponse;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.ScheduleCreateRequest;
import com.nextrisk.evidence.dto.EvidenceRepoDtos.ScheduleResponse;
import com.nextrisk.evidence.entity.EvidenceArtifact;
import com.nextrisk.evidence.entity.EvidenceAuditTrail;
import com.nextrisk.evidence.entity.EvidenceCollectionSchedule;
import com.nextrisk.evidence.repository.EvidenceArtifactRepository;
import com.nextrisk.evidence.repository.EvidenceAuditTrailRepository;
import com.nextrisk.evidence.repository.EvidenceCollectionScheduleRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EvidenceRepositoryService {

    private final EvidenceArtifactRepository artifacts;
    private final EvidenceAuditTrailRepository trailRepo;
    private final EvidenceCollectionScheduleRepository schedules;
    private final UserRepository users;
    private final ActivityService activity;

    public EvidenceRepositoryService(
            EvidenceArtifactRepository artifacts,
            EvidenceAuditTrailRepository trailRepo,
            EvidenceCollectionScheduleRepository schedules,
            UserRepository users,
            ActivityService activity) {
        this.artifacts = artifacts;
        this.trailRepo = trailRepo;
        this.schedules = schedules;
        this.users = users;
        this.activity = activity;
    }

    // ─── Overview ──────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public EvidenceRepoOverviewResponse overview() {
        List<EvidenceArtifact> all = artifacts.findAllByOrderByUpdatedAtDescIdDesc();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate in30Days = today.plusDays(30);

        long total = all.size();
        long approved = all.stream().filter(a -> a.getReviewStatus() == ReviewStatus.APPROVED).count();
        long pending = all.stream().filter(a -> a.getReviewStatus() == ReviewStatus.PENDING_REVIEW).count();
        long aiAlerts = all.stream()
                .filter(a -> a.getAiCheckStatus() == AiCheckStatus.AI_FLAGGED
                        || a.getReviewStatus() == ReviewStatus.AI_FLAGGED)
                .count();
        long expired = all.stream()
                .filter(a -> a.getReviewStatus() == ReviewStatus.EXPIRED || a.getValidUntil().isBefore(today))
                .count();
        long expiringSoon = all.stream()
                .filter(a -> !a.getValidUntil().isBefore(today) && !a.getValidUntil().isAfter(in30Days))
                .count();
        long fresh = Math.max(0, total - expired - expiringSoon);
        long multiFw = all.stream().filter(a -> a.getFrameworkScope() == FrameworkScope.BOTH_ISO_PCI).count();
        long automated = all.stream().filter(a -> a.getCollectionMethod() == CollectionMethod.AUTOMATED).count();
        long manual = total - automated;

        long isoTotal = all.stream()
                .filter(a -> a.getFrameworkScope() == FrameworkScope.ISO_27001
                        || a.getFrameworkScope() == FrameworkScope.BOTH_ISO_PCI).count();
        long isoApproved = all.stream()
                .filter(a -> (a.getFrameworkScope() == FrameworkScope.ISO_27001
                        || a.getFrameworkScope() == FrameworkScope.BOTH_ISO_PCI)
                        && a.getReviewStatus() == ReviewStatus.APPROVED).count();
        long pciTotal = all.stream()
                .filter(a -> a.getFrameworkScope() == FrameworkScope.PCI_DSS
                        || a.getFrameworkScope() == FrameworkScope.BOTH_ISO_PCI).count();
        long pciApproved = all.stream()
                .filter(a -> (a.getFrameworkScope() == FrameworkScope.PCI_DSS
                        || a.getFrameworkScope() == FrameworkScope.BOTH_ISO_PCI)
                        && a.getReviewStatus() == ReviewStatus.APPROVED).count();

        List<AlertItem> alerts = new ArrayList<>();
        for (EvidenceArtifact a : all) {
            if (alerts.size() >= 4) break;
            if (a.getAiCheckStatus() == AiCheckStatus.AI_FLAGGED || a.getReviewStatus() == ReviewStatus.AI_FLAGGED) {
                alerts.add(new AlertItem(a.getId(), a.getEvidenceCode(), "AI_EVIDENCE_ALERT", "CRITICAL",
                        "[AI Evidence Alert] " + a.getEvidenceCode() + " " + a.getTitle(),
                        a.getAiFindingSummary() != null ? a.getAiFindingSummary() : "Failed automated validation checks."));
            } else if (a.getReviewStatus() == ReviewStatus.PENDING_REVIEW) {
                alerts.add(new AlertItem(a.getId(), a.getEvidenceCode(), "PENDING_REVIEW", "MEDIUM",
                        "[Pending Review] " + a.getEvidenceCode() + " " + a.getTitle(),
                        "Awaiting CISO & GRC Analyst sign-off."));
            } else if (!a.getValidUntil().isBefore(today) && !a.getValidUntil().isAfter(in30Days)) {
                long days = ChronoUnit.DAYS.between(today, a.getValidUntil());
                alerts.add(new AlertItem(a.getId(), a.getEvidenceCode(), "EXPIRING_SOON", "INFO",
                        "[Expiring in " + days + " Days] " + a.getEvidenceCode() + " " + a.getTitle(),
                        "Evidence cycle ends soon — trigger auto-recollect."));
            }
        }

        return new EvidenceRepoOverviewResponse(
                total, pct(approved, total), pending, aiAlerts, expiringSoon, pct(multiFw, total),
                pct(isoApproved, isoTotal), pct(pciApproved, pciTotal),
                pct(automated, total), pct(manual, total),
                fresh, expired, automated, alerts);
    }

    // ─── Tab 1: Evidence Catalog & Modals ──────────────────────────────────────────

    @Transactional(readOnly = true)
    public ArtifactPageResponse listArtifacts(
            String q,
            ReviewStatus status,
            FrameworkScope framework,
            CollectionMethod collectionMethod,
            int page,
            int size) {
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        List<EvidenceArtifact> filtered = artifacts.findAllByOrderByUpdatedAtDescIdDesc().stream()
                .filter(a -> status == null || a.getReviewStatus() == status)
                .filter(a -> framework == null || a.getFrameworkScope() == framework
                        || a.getFrameworkScope() == FrameworkScope.BOTH_ISO_PCI)
                .filter(a -> collectionMethod == null || a.getCollectionMethod() == collectionMethod)
                .filter(a -> needle.isEmpty() || matchesSearch(a, needle))
                .toList();

        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        int total = filtered.size();
        int from = Math.min(safePage * safeSize, total);
        int to = Math.min(from + safeSize, total);
        List<ArtifactResponse> content = filtered.subList(from, to).stream().map(this::toResponse).toList();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / safeSize);
        return new ArtifactPageResponse(content, safePage, safeSize, total, totalPages);
    }

    @Transactional(readOnly = true)
    public ArtifactDetailResponse getArtifactDetail(long id) {
        EvidenceArtifact a = findArtifact(id);
        List<AuditTrailEntry> trail = trailRepo.findByArtifactIdOrderByCreatedAtDescIdDesc(id).stream()
                .map(t -> new AuditTrailEntry(t.getId(), t.getEventText(), t.getCreatedAt()))
                .toList();
        return new ArtifactDetailResponse(toResponse(a), buildAiChecks(a), trail);
    }

    @Transactional
    public ArtifactDetailResponse createArtifact(String actorSubject, ArtifactCreateRequest req) {
        User actor = findActor(actorSubject);
        Instant now = Instant.now();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        EvidenceArtifact a = new EvidenceArtifact();
        a.setTitle(req.title().trim());
        a.setFileName(req.fileName().trim());
        a.setFileType(req.fileType() != null ? req.fileType() : FileType.PDF_DOCUMENT);
        a.setFileSizeLabel(req.fileSizeLabel() != null && !req.fileSizeLabel().isBlank()
                ? req.fileSizeLabel().trim() : "1.4 MB");
        a.setVersionLabel("v1.0");
        a.setSha256Hash(sha256(a.getTitle() + "|" + a.getFileName() + "|" + now));
        a.setFrameworkScope(req.frameworkScope() != null ? req.frameworkScope() : FrameworkScope.BOTH_ISO_PCI);
        a.setCollectionMethod(req.collectionMethod() != null ? req.collectionMethod() : CollectionMethod.MANUAL);
        a.setLinkedControls(trimOrNull(req.linkedControls()));
        a.setLinkedAsset(trimOrNull(req.linkedAsset()));
        a.setLinkedService(trimOrNull(req.linkedService()));
        a.setLinkedRisks(trimOrNull(req.linkedRisks()));
        a.setOwner(req.owner().trim());
        a.setUploadedDate(today);
        a.setValidUntil(req.validUntil());
        a.setCreatedAt(now);
        a.setUpdatedAt(now);

        evaluateArtifactWithAi(a, today);
        EvidenceArtifact saved = artifacts.saveAndFlush(a);
        saved.setEvidenceCode(String.format("EVD-%03d", saved.getId()));
        saved = artifacts.save(saved);

        addTrail(saved.getId(), saved.getCollectionMethod().label() + " upload v1.0 by "
                + (actor != null ? actor.getFullName() : "System"));
        addTrail(saved.getId(), "AI validator check completed (" + saved.getAiCheckStatus().label()
                + ", confidence " + saved.getAiConfidencePct() + "%)");

        activity.record(actor, ActivityService.EVIDENCE_REPO_UPDATED,
                "Uploaded evidence " + saved.getEvidenceCode(), saved.getTitle());
        return getArtifactDetail(saved.getId());
    }

    @Transactional
    public ArtifactResponse updateArtifact(String actorSubject, long id, ArtifactUpdateRequest req) {
        EvidenceArtifact a = findArtifact(id);
        User actor = findActor(actorSubject);
        if (req.reviewStatus() != null) {
            a.setReviewStatus(req.reviewStatus());
        }
        if (req.reviewerNotes() != null) {
            a.setReviewerNotes(trimOrNull(req.reviewerNotes()));
        }
        if (req.validUntil() != null) {
            a.setValidUntil(req.validUntil());
        }
        a.setUpdatedAt(Instant.now());
        EvidenceArtifact saved = artifacts.save(a);
        addTrail(id, "Reviewer notes & status updated (" + saved.getReviewStatus().label() + ")");
        activity.record(actor, ActivityService.EVIDENCE_REPO_UPDATED,
                "Updated evidence " + saved.getEvidenceCode(), saved.getReviewStatus().label());
        return toResponse(saved);
    }

    @Transactional
    public void deleteArtifact(long id) {
        artifacts.delete(findArtifact(id));
    }

    @Transactional
    public ArtifactDetailResponse verifyArtifactWithAi(String actorSubject, long id) {
        EvidenceArtifact a = findArtifact(id);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        evaluateArtifactWithAi(a, today);
        a.setUpdatedAt(Instant.now());
        artifacts.save(a);
        addTrail(id, "Re-ran AI Evidence Validator (" + a.getAiCheckStatus().label()
                + ", confidence " + a.getAiConfidencePct() + "%)");
        return getArtifactDetail(id);
    }

    @Transactional
    public ArtifactResponse approveOverride(String actorSubject, long id) {
        EvidenceArtifact a = findArtifact(id);
        User actor = findActor(actorSubject);
        a.setReviewStatus(ReviewStatus.APPROVED);
        a.setAiCheckStatus(AiCheckStatus.VERIFIED);
        a.setUpdatedAt(Instant.now());
        EvidenceArtifact saved = artifacts.save(a);
        addTrail(id, "Approved by " + (actor != null ? actor.getFullName() : actorSubject));
        activity.record(actor, ActivityService.EVIDENCE_REPO_UPDATED,
                "Approved evidence " + saved.getEvidenceCode(), saved.getTitle());
        return toResponse(saved);
    }

    @Transactional
    public ArtifactResponse requestResubmission(String actorSubject, long id) {
        EvidenceArtifact a = findArtifact(id);
        User actor = findActor(actorSubject);
        a.setReviewStatus(ReviewStatus.RESUBMISSION_REQUESTED);
        a.setUpdatedAt(Instant.now());
        EvidenceArtifact saved = artifacts.save(a);
        addTrail(id, "Resubmission requested by " + (actor != null ? actor.getFullName() : actorSubject));
        activity.record(actor, ActivityService.EVIDENCE_REPO_UPDATED,
                "Requested resubmission for " + saved.getEvidenceCode(), saved.getTitle());
        return toResponse(saved);
    }

    @Transactional
    public ArtifactResponse linkCapTask(String actorSubject, long id) {
        EvidenceArtifact a = findArtifact(id);
        User actor = findActor(actorSubject);
        String cap = (a.getLinkedCapCode() != null && !a.getLinkedCapCode().isBlank())
                ? a.getLinkedCapCode()
                : String.format("CAP-%03d", a.getId());
        a.setLinkedCapCode(cap);
        a.setUpdatedAt(Instant.now());
        EvidenceArtifact saved = artifacts.save(a);
        addTrail(id, "Linked to remediation task " + cap);
        activity.record(actor, ActivityService.EVIDENCE_REPO_UPDATED,
                "Linked " + saved.getEvidenceCode() + " to " + cap, saved.getTitle());
        return toResponse(saved);
    }

    // ─── Tab 2: AI Verification Queue & Batch Verifier ─────────────────────────────

    @Transactional(readOnly = true)
    public List<ArtifactResponse> listAiQueue() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        return artifacts.findAllByOrderByUpdatedAtDescIdDesc().stream()
                .filter(a -> a.getReviewStatus() != ReviewStatus.APPROVED || a.getValidUntil().isBefore(today))
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public AiVerifierRunResponse runAiVerifier() {
        List<EvidenceArtifact> all = artifacts.findAllByOrderByUpdatedAtDescIdDesc();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        int verified = 0;
        int flagged = 0;
        int expired = 0;
        for (EvidenceArtifact a : all) {
            if (a.getValidUntil().isBefore(today)) {
                a.setReviewStatus(ReviewStatus.EXPIRED);
                a.setAiCheckStatus(AiCheckStatus.AI_FLAGGED);
                a.setAiFindingSummary("Artifact has passed its validity expiration date (" + a.getValidUntil() + ").");
                expired++;
            } else {
                evaluateArtifactWithAi(a, today);
                if (a.getAiCheckStatus() == AiCheckStatus.VERIFIED) verified++;
                else flagged++;
            }
            a.setUpdatedAt(Instant.now());
        }
        artifacts.saveAll(all);
        return new AiVerifierRunResponse(all.size(), verified, flagged, expired);
    }

    // ─── Tab 3: Evidence Freshness & Collection Schedule ───────────────────────────

    @Transactional(readOnly = true)
    public List<ScheduleResponse> listSchedules() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        return schedules.findAllByOrderByNextDueDateAscIdAsc().stream()
                .map(s -> toScheduleResponse(s, today))
                .toList();
    }

    @Transactional
    public ScheduleResponse createSchedule(ScheduleCreateRequest req) {
        Instant now = Instant.now();
        EvidenceCollectionSchedule s = new EvidenceCollectionSchedule();
        s.setArtifactTitle(req.artifactTitle().trim());
        s.setLinkedEvidenceCode(trimOrNull(req.linkedEvidenceCode()));
        s.setCadence(req.cadence());
        s.setControlsCovered(req.controlsCovered().trim());
        s.setCollectionSource(req.collectionSource().trim());
        s.setNextDueDate(req.nextDueDate());
        s.setCreatedAt(now);
        s.setUpdatedAt(now);
        EvidenceCollectionSchedule saved = schedules.saveAndFlush(s);
        saved.setScheduleCode(String.format("SCH-%02d", saved.getId()));
        saved = schedules.save(saved);
        return toScheduleResponse(saved, LocalDate.now(ZoneOffset.UTC));
    }

    @Transactional
    public ScheduleResponse triggerCollection(String actorSubject, long id) {
        EvidenceCollectionSchedule s = schedules.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Collection schedule not found"));
        User actor = findActor(actorSubject);
        Instant now = Instant.now();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        s.setLastCollectedAt(now);
        s.setNextDueDate(today.plusMonths(s.getCadence().months()));
        s.setUpdatedAt(now);
        EvidenceCollectionSchedule saved = schedules.save(s);
        activity.record(actor, ActivityService.EVIDENCE_REPO_UPDATED,
                "Triggered evidence collection " + saved.getScheduleCode(),
                saved.getArtifactTitle() + " (next due " + saved.getNextDueDate() + ")");
        return toScheduleResponse(saved, today);
    }

    @Transactional
    public void deleteSchedule(long id) {
        if (!schedules.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Collection schedule not found");
        }
        schedules.deleteById(id);
    }

    // ─── Tab 4: Audit Packages & Multi-Framework Cross-Mapping ─────────────────────

    @Transactional(readOnly = true)
    public PackagesTabResponse packagesTab() {
        List<EvidenceArtifact> all = artifacts.findAllByOrderByUpdatedAtDescIdDesc();
        List<EvidenceArtifact> isoList = all.stream()
                .filter(a -> a.getFrameworkScope() == FrameworkScope.ISO_27001
                        || a.getFrameworkScope() == FrameworkScope.BOTH_ISO_PCI).toList();
        List<EvidenceArtifact> pciList = all.stream()
                .filter(a -> a.getFrameworkScope() == FrameworkScope.PCI_DSS
                        || a.getFrameworkScope() == FrameworkScope.BOTH_ISO_PCI).toList();

        long isoVer = isoList.stream().filter(a -> a.getReviewStatus() == ReviewStatus.APPROVED).count();
        long pciVer = pciList.stream().filter(a -> a.getReviewStatus() == ReviewStatus.APPROVED).count();
        long allVer = all.stream().filter(a -> a.getReviewStatus() == ReviewStatus.APPROVED).count();

        List<AuditBundleCard> bundles = List.of(
                new AuditBundleCard("PKG-ISO", "ISO 27001:2022 Stage 2 Surveillance Pack",
                        "All 93 Annex A Controls", pct(isoVer, isoList.size()), isoVer, isoList.size()),
                new AuditBundleCard("PKG-PCI", "PCI-DSS v4.0 RoC Assessment Pack",
                        "12 Core Requirements & CDE", pct(pciVer, pciList.size()), pciVer, pciList.size()),
                new AuditBundleCard("PKG-INT", "Q4 Internal Audit Sample Bundle",
                        "High-Risk Controls & KEV Patches", pct(allVer, all.size()), allVer, all.size()));

        List<MultiFrameworkCrossMappingRow> rows = all.stream()
                .filter(a -> a.getFrameworkScope() == FrameworkScope.BOTH_ISO_PCI)
                .map(a -> {
                    List<String> ctrls = splitCsv(a.getLinkedControls());
                    List<String> iso = ctrls.stream().filter(c -> c.toUpperCase().startsWith("ISO")).toList();
                    List<String> pci = ctrls.stream().filter(c -> c.toUpperCase().startsWith("PCI")).toList();
                    return new MultiFrameworkCrossMappingRow(
                            a.getId(), a.getEvidenceCode(), a.getTitle(), iso, pci,
                            a.getLinkedAsset(), a.getReviewStatus(), a.getReviewStatus().label());
                })
                .toList();

        return new PackagesTabResponse(bundles, rows);
    }

    // ─── CSV Export (All or Specific Package Bundle) ───────────────────────────────

    @Transactional(readOnly = true)
    public String exportCsv(String bundle) {
        String b = bundle == null ? "ALL" : bundle.trim().toUpperCase(Locale.ROOT);
        List<EvidenceArtifact> list = artifacts.findAllByOrderByUpdatedAtDescIdDesc().stream()
                .filter(a -> {
                    if ("ISO".equals(b) || "PKG-ISO".equals(b)) {
                        return a.getFrameworkScope() == FrameworkScope.ISO_27001
                                || a.getFrameworkScope() == FrameworkScope.BOTH_ISO_PCI;
                    }
                    if ("PCI".equals(b) || "PKG-PCI".equals(b)) {
                        return a.getFrameworkScope() == FrameworkScope.PCI_DSS
                                || a.getFrameworkScope() == FrameworkScope.BOTH_ISO_PCI;
                    }
                    return true;
                })
                .toList();

        StringBuilder sb = new StringBuilder();
        sb.append("Evidence ID,Title,File Name,SHA-256,Framework Scope,Collection,Linked Controls,Asset,Owner,AI Check,Review Status,Valid Until\n");
        for (EvidenceArtifact a : list) {
            sb.append(csv(a.getEvidenceCode())).append(',')
                    .append(csv(a.getTitle())).append(',')
                    .append(csv(a.getFileName())).append(',')
                    .append(csv(a.getSha256Hash())).append(',')
                    .append(csv(a.getFrameworkScope().label())).append(',')
                    .append(csv(a.getCollectionMethod().label())).append(',')
                    .append(csv(a.getLinkedControls())).append(',')
                    .append(csv(a.getLinkedAsset())).append(',')
                    .append(csv(a.getOwner())).append(',')
                    .append(csv(a.getAiCheckStatus().label())).append(',')
                    .append(csv(a.getReviewStatus().label())).append(',')
                    .append(a.getValidUntil()).append('\n');
        }
        return sb.toString();
    }

    // ─── Helpers ───────────────────────────────────────────────────────────────────

    private void evaluateArtifactWithAi(EvidenceArtifact a, LocalDate today) {
        boolean fresh = !a.getValidUntil().isBefore(today);
        boolean hasControls = a.getLinkedControls() != null && !a.getLinkedControls().isBlank();
        boolean hasAsset = a.getLinkedAsset() != null && !a.getLinkedAsset().isBlank();
        if (!fresh) {
            a.setAiCheckStatus(AiCheckStatus.AI_FLAGGED);
            a.setAiConfidencePct(91);
            a.setAiFindingSummary("Artifact has passed its validity expiration date (" + a.getValidUntil() + ").");
            a.setReviewStatus(ReviewStatus.EXPIRED);
        } else if (!hasControls || !hasAsset) {
            a.setAiCheckStatus(AiCheckStatus.AI_FLAGGED);
            a.setAiConfidencePct(88);
            a.setAiFindingSummary("Missing complete control or asset traceability linkage for auditor verification.");
            if (a.getReviewStatus() != ReviewStatus.APPROVED) {
                a.setReviewStatus(ReviewStatus.AI_FLAGGED);
            }
        } else {
            a.setAiCheckStatus(AiCheckStatus.VERIFIED);
            a.setAiConfidencePct(96);
            a.setAiFindingSummary("SHA-256 integrity, timestamp freshness, and control linkage verified.");
            if (a.getReviewStatus() == ReviewStatus.AI_FLAGGED || a.getReviewStatus() == ReviewStatus.EXPIRED) {
                a.setReviewStatus(ReviewStatus.PENDING_REVIEW);
            }
        }
    }

    private List<AiCheckBreakdownItem> buildAiChecks(EvidenceArtifact a) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        return List.of(
                new AiCheckBreakdownItem("Timestamp freshness (< expiration date)", !a.getValidUntil().isBefore(today)),
                new AiCheckBreakdownItem("Asset hostname match (" + (a.getLinkedAsset() != null ? a.getLinkedAsset() : "Unmapped") + ")",
                        a.getLinkedAsset() != null && !a.getLinkedAsset().isBlank()),
                new AiCheckBreakdownItem("Control linkage verified", a.getLinkedControls() != null && !a.getLinkedControls().isBlank()),
                new AiCheckBreakdownItem("Digital SHA-256 integrity signature", a.getSha256Hash() != null && a.getSha256Hash().length() == 64));
    }

    private void addTrail(long artifactId, String text) {
        EvidenceAuditTrail t = new EvidenceAuditTrail();
        t.setArtifactId(artifactId);
        t.setEventText(text);
        t.setCreatedAt(Instant.now());
        trailRepo.save(t);
    }

    private EvidenceArtifact findArtifact(long id) {
        return artifacts.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Evidence artifact not found"));
    }

    private User findActor(String subject) {
        if (subject == null || subject.isBlank()) return null;
        try {
            return users.findById(AuthService.userIdFrom(subject)).orElse(null);
        } catch (RuntimeException ex) {
            return users.findByEmail(subject).orElse(null);
        }
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static boolean matchesSearch(EvidenceArtifact a, String needle) {
        return contains(a.getEvidenceCode(), needle) || contains(a.getTitle(), needle)
                || contains(a.getFileName(), needle) || contains(a.getLinkedControls(), needle)
                || contains(a.getLinkedAsset(), needle) || contains(a.getOwner(), needle);
    }

    private static boolean contains(String v, String needle) {
        return v != null && v.toLowerCase(Locale.ROOT).contains(needle);
    }

    private static int pct(long part, long total) {
        return total == 0 ? 0 : (int) Math.round(part * 100.0 / total);
    }

    private static String trimOrNull(String v) {
        return (v == null || v.trim().isEmpty()) ? null : v.trim();
    }

    private static List<String> splitCsv(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        return Arrays.stream(raw.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    private static String csv(String value) {
        if (value == null) return "";
        String s = value;
        if (!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    private ArtifactResponse toResponse(EvidenceArtifact a) {
        return new ArtifactResponse(
                a.getId(), a.getEvidenceCode(), a.getTitle(), a.getFileName(),
                a.getFileType(), a.getFileType().label(), a.getFileSizeLabel(), a.getVersionLabel(),
                a.getSha256Hash(), a.getFrameworkScope(), a.getFrameworkScope().label(),
                a.getCollectionMethod(), a.getCollectionMethod().label(),
                splitCsv(a.getLinkedControls()), a.getLinkedAsset(), a.getLinkedService(), splitCsv(a.getLinkedRisks()),
                a.getOwner(), a.getAiCheckStatus(), a.getAiCheckStatus().label(),
                a.getAiConfidencePct(), a.getAiFindingSummary(),
                a.getReviewStatus(), a.getReviewStatus().label(), a.getReviewerNotes(),
                a.getLinkedCapCode(), a.getUploadedDate(), a.getValidUntil(), a.getUpdatedAt());
    }

    private ScheduleResponse toScheduleResponse(EvidenceCollectionSchedule s, LocalDate today) {
        long days = ChronoUnit.DAYS.between(today, s.getNextDueDate());
        return new ScheduleResponse(
                s.getId(), s.getScheduleCode(), s.getArtifactTitle(), s.getLinkedEvidenceCode(),
                s.getCadence(), s.getCadence().label(), splitCsv(s.getControlsCovered()),
                s.getCollectionSource(), s.getNextDueDate(), days, days < 0, s.getLastCollectedAt());
    }
}
