package com.nextrisk.compliance.service;

import com.nextrisk.activity.ActivityService;
import com.nextrisk.asset.entity.BusinessService;
import com.nextrisk.asset.repository.BusinessServiceRepository;
import com.nextrisk.auth.entity.User;
import com.nextrisk.auth.repository.UserRepository;
import com.nextrisk.common.ApiException;
import com.nextrisk.compliance.ComplianceEnums.AiAlertSeverity;
import com.nextrisk.compliance.ComplianceEnums.AiAlertType;
import com.nextrisk.compliance.ComplianceEnums.ChecklistCategory;
import com.nextrisk.compliance.ComplianceEnums.ComplianceFramework;
import com.nextrisk.compliance.ComplianceEnums.ComplianceStatus;
import com.nextrisk.compliance.ComplianceEnums.EvidenceVerificationStatus;
import com.nextrisk.compliance.ComplianceEnums.GapSeverity;
import com.nextrisk.compliance.ComplianceEnums.ThemeGroup;
import com.nextrisk.compliance.dto.ComplianceDtos.AiAlertResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.AiGapMapperRunResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.ChecklistCategoryGroup;
import com.nextrisk.compliance.dto.ComplianceDtos.ChecklistItemCreateRequest;
import com.nextrisk.compliance.dto.ComplianceDtos.ChecklistItemResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.ChecklistResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.ChecklistToggleResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.ComplianceOverviewResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.ControlDetailResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.ControlPageResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.ControlRequest;
import com.nextrisk.compliance.dto.ComplianceDtos.ControlResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.CrossMappingListResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.CrossMappingRequest;
import com.nextrisk.compliance.dto.ComplianceDtos.CrossMappingResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.EscalateCapRequest;
import com.nextrisk.compliance.dto.ComplianceDtos.EvidenceCreateRequest;
import com.nextrisk.compliance.dto.ComplianceDtos.EvidenceResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.EvidenceStatusRequest;
import com.nextrisk.compliance.dto.ComplianceDtos.OpenGapsPageResponse;
import com.nextrisk.compliance.dto.ComplianceDtos.ThemeReadinessItem;
import com.nextrisk.compliance.entity.ComplianceAiAlert;
import com.nextrisk.compliance.entity.ComplianceChecklistItem;
import com.nextrisk.compliance.entity.ComplianceControl;
import com.nextrisk.compliance.entity.ComplianceCrossMapping;
import com.nextrisk.compliance.entity.ComplianceEvidence;
import com.nextrisk.compliance.repository.ComplianceAiAlertRepository;
import com.nextrisk.compliance.repository.ComplianceChecklistItemRepository;
import com.nextrisk.compliance.repository.ComplianceControlRepository;
import com.nextrisk.compliance.repository.ComplianceCrossMappingRepository;
import com.nextrisk.compliance.repository.ComplianceEvidenceRepository;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ComplianceService {

    private static final long MAX_EVIDENCE_BYTES = 25L * 1024 * 1024;
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "application/pdf",
            "image/png",
            "image/jpeg",
            "text/csv",
            "application/csv",
            "application/vnd.ms-excel");

    private final ComplianceControlRepository controls;
    private final ComplianceEvidenceRepository evidenceRepo;
    private final ComplianceCrossMappingRepository crossMappings;
    private final ComplianceChecklistItemRepository checklistRepo;
    private final ComplianceAiAlertRepository alertRepo;
    private final BusinessServiceRepository businessServices;
    private final UserRepository users;
    private final ActivityService activity;

    public ComplianceService(
            ComplianceControlRepository controls,
            ComplianceEvidenceRepository evidenceRepo,
            ComplianceCrossMappingRepository crossMappings,
            ComplianceChecklistItemRepository checklistRepo,
            ComplianceAiAlertRepository alertRepo,
            BusinessServiceRepository businessServices,
            UserRepository users,
            ActivityService activity) {
        this.controls = controls;
        this.evidenceRepo = evidenceRepo;
        this.crossMappings = crossMappings;
        this.checklistRepo = checklistRepo;
        this.alertRepo = alertRepo;
        this.businessServices = businessServices;
        this.users = users;
        this.activity = activity;
    }

    // ─── Overview ──────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public ComplianceOverviewResponse overview() {
        List<ComplianceControl> allControls = controls.findAll();
        List<ComplianceEvidence> allEvidence = evidenceRepo.findAll();
        List<ComplianceChecklistItem> checklist = checklistRepo.findAll();
        List<ComplianceAiAlert> activeAlerts = alertRepo.findByResolvedFalseOrderByCreatedAtDescIdDesc();

        List<ComplianceControl> isoControls = allControls.stream()
                .filter(c -> c.getFramework() == ComplianceFramework.ISO_27001_2022)
                .toList();
        List<ComplianceControl> pciControls = allControls.stream()
                .filter(c -> c.getFramework() == ComplianceFramework.PCI_DSS_V4)
                .toList();

        int overallScore = compliancePercentage(allControls);
        int isoScore = compliancePercentage(isoControls);
        long isoImplemented = isoControls.stream().filter(c -> c.getStatus() == ComplianceStatus.COMPLIANT).count();
        int pciScore = compliancePercentage(pciControls);
        long pciOpenGaps = pciControls.stream().filter(c -> c.getStatus() != ComplianceStatus.COMPLIANT).count();

        List<ComplianceControl> openGaps = allControls.stream()
                .filter(c -> c.getStatus() != ComplianceStatus.COMPLIANT)
                .toList();
        long openCritical = openGaps.stream().filter(c -> c.getSeverity() == GapSeverity.CRITICAL).count();
        long openHigh = openGaps.stream().filter(c -> c.getSeverity() == GapSeverity.HIGH).count();

        long totalEv = allEvidence.size();
        long verifiedEv = allEvidence.stream()
                .filter(e -> e.getVerificationStatus() == EvidenceVerificationStatus.VERIFIED)
                .count();
        long pendingEv = allEvidence.stream()
                .filter(e -> e.getVerificationStatus() == EvidenceVerificationStatus.PENDING_REVIEW)
                .count();
        int verifiedEvPct = totalEv == 0 ? 0 : (int) Math.round(verifiedEv * 100.0 / totalEv);

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        List<ComplianceControl> activeCaps = openGaps.stream()
                .filter(c -> c.getCapTaskCode() != null && !c.getCapTaskCode().isBlank())
                .toList();
        long overdueCaps = activeCaps.stream()
                .filter(c -> c.getTargetClosureDate() != null && c.getTargetClosureDate().isBefore(today))
                .count();
        long onTrackCaps = activeCaps.size() - overdueCaps;

        long checklistDone = checklist.stream().filter(ComplianceChecklistItem::isCompleted).count();
        int auditReadinessPct = checklist.isEmpty() ? 0 : (int) Math.round(checklistDone * 100.0 / checklist.size());

        List<ThemeReadinessItem> isoThemes = new ArrayList<>();
        List<ThemeReadinessItem> pciGroups = new ArrayList<>();
        for (ThemeGroup tg : ThemeGroup.values()) {
            List<ComplianceControl> subset = allControls.stream()
                    .filter(c -> c.getThemeGroup() == tg)
                    .toList();
            long compliant = subset.stream().filter(c -> c.getStatus() == ComplianceStatus.COMPLIANT).count();
            ThemeReadinessItem item = new ThemeReadinessItem(tg, tg.label(), subset.size(), compliant,
                    compliancePercentage(subset));
            if (tg.framework() == ComplianceFramework.ISO_27001_2022) {
                isoThemes.add(item);
            } else {
                pciGroups.add(item);
            }
        }

        List<AiAlertResponse> alertDtos = activeAlerts.stream().map(this::toAlertResponse).toList();

        return new ComplianceOverviewResponse(
                overallScore,
                isoScore,
                isoImplemented,
                isoControls.size(),
                pciScore,
                pciOpenGaps,
                openGaps.size(),
                openCritical,
                openHigh,
                verifiedEvPct,
                pendingEv,
                activeCaps.size(),
                overdueCaps,
                onTrackCaps,
                auditReadinessPct,
                isoThemes,
                pciGroups,
                alertDtos);
    }

    // ─── Controls & Gap Register (Tab 1) ───────────────────────────────────────────

    @Transactional(readOnly = true)
    public ControlPageResponse listControls(
            String q,
            ComplianceStatus status,
            ComplianceFramework framework,
            GapSeverity severity,
            int page,
            int size) {
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));

        Map<Long, Long> evCounts = evidenceCountMap();
        List<ComplianceControl> filtered = controls.findAllByOrderByUpdatedAtDescIdDesc().stream()
                .filter(c -> status == null || c.getStatus() == status)
                .filter(c -> framework == null || c.getFramework() == framework)
                .filter(c -> severity == null || c.getSeverity() == severity)
                .filter(c -> needle.isEmpty() || matchesSearch(c, needle))
                .toList();

        int total = filtered.size();
        int from = Math.min(safePage * safeSize, total);
        int to = Math.min(from + safeSize, total);
        List<ControlResponse> content = filtered.subList(from, to).stream()
                .map(c -> toControlResponse(c, evCounts.getOrDefault(c.getId(), 0L)))
                .toList();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / safeSize);

        return new ControlPageResponse(content, safePage, safeSize, total, totalPages);
    }

    @Transactional(readOnly = true)
    public ControlDetailResponse getControl(long id) {
        ComplianceControl c = findControl(id);
        List<EvidenceResponse> evList = evidenceRepo.findByControlIdOrderByCreatedAtDescIdDesc(id).stream()
                .map(e -> toEvidenceResponse(e, c.getControlCode()))
                .toList();
        return new ControlDetailResponse(toControlResponse(c, evList.size()), evList);
    }

    @Transactional
    public ControlResponse createControl(String actorEmail, ControlRequest req) {
        String code = req.controlCode().trim();
        if (controls.existsByControlCodeIgnoreCase(code)) {
            throw new ApiException(HttpStatus.CONFLICT, "Control code '" + code + "' already exists");
        }
        User actor = findActor(actorEmail);
        Instant now = Instant.now();
        ComplianceControl c = new ComplianceControl();
        applyControlRequest(c, req, code);
        c.setCreatedBy(actor == null ? null : actor.getId());
        c.setCreatedAt(now);
        c.setUpdatedAt(now);
        if (c.getStatus() == ComplianceStatus.COMPLIANT) {
            c.setRemediatedAt(now);
        }
        ComplianceControl saved = controls.save(c);
        activity.record(actor, ActivityService.COMPLIANCE_CONTROL_CREATED,
                "Logged compliance control " + saved.getControlCode(),
                saved.getFramework().label() + " · " + saved.getTitle() + " (" + saved.getStatus().label() + ")");
        return toControlResponse(saved, 0L);
    }

    @Transactional
    public ControlResponse updateControl(String actorEmail, long id, ControlRequest req) {
        ComplianceControl c = findControl(id);
        String code = req.controlCode().trim();
        controls.findByControlCodeIgnoreCase(code).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new ApiException(HttpStatus.CONFLICT, "Control code '" + code + "' already exists");
            }
        });
        User actor = findActor(actorEmail);
        ComplianceStatus previousStatus = c.getStatus();
        applyControlRequest(c, req, code);
        Instant now = Instant.now();
        c.setUpdatedAt(now);
        if (c.getStatus() == ComplianceStatus.COMPLIANT && previousStatus != ComplianceStatus.COMPLIANT) {
            c.setRemediatedAt(now);
        } else if (c.getStatus() != ComplianceStatus.COMPLIANT) {
            c.setRemediatedAt(null);
        }
        ComplianceControl saved = controls.save(c);
        activity.record(actor, ActivityService.COMPLIANCE_CONTROL_UPDATED,
                "Updated compliance control " + saved.getControlCode(),
                saved.getTitle() + " (" + saved.getStatus().label() + ")");
        return toControlResponse(saved, evidenceRepo.countByControlId(id));
    }

    @Transactional
    public void deleteControl(String actorEmail, long id) {
        ComplianceControl c = findControl(id);
        User actor = findActor(actorEmail);
        String code = c.getControlCode();
        String title = c.getTitle();
        controls.delete(c);
        activity.record(actor, ActivityService.COMPLIANCE_CONTROL_DELETED,
                "Deleted compliance control " + code, title);
    }

    @Transactional
    public ControlResponse escalateToCap(String actorEmail, long id, EscalateCapRequest req) {
        ComplianceControl c = findControl(id);
        User actor = findActor(actorEmail);
        String capCode = (req != null && req.capTaskCode() != null && !req.capTaskCode().isBlank())
                ? req.capTaskCode().trim()
                : (c.getCapTaskCode() != null && !c.getCapTaskCode().isBlank()
                        ? c.getCapTaskCode()
                        : String.format("CAP-%03d", c.getId()));
        LocalDate targetDate = (req != null && req.targetClosureDate() != null)
                ? req.targetClosureDate()
                : (c.getTargetClosureDate() != null
                        ? c.getTargetClosureDate()
                        : LocalDate.now(ZoneOffset.UTC).plusDays(14));
        c.setCapTaskCode(capCode);
        c.setTargetClosureDate(targetDate);
        if (c.getStatus() == ComplianceStatus.COMPLIANT) {
            c.setStatus(ComplianceStatus.PARTIAL);
            c.setRemediatedAt(null);
        }
        c.setUpdatedAt(Instant.now());
        ComplianceControl saved = controls.save(c);
        activity.record(actor, ActivityService.COMPLIANCE_CONTROL_UPDATED,
                "Escalated " + saved.getControlCode() + " to " + capCode,
                "Target closure: " + targetDate);
        return toControlResponse(saved, evidenceRepo.countByControlId(id));
    }

    // ─── Open Gaps & Remediation CAP (Tab 3) ───────────────────────────────────────

    @Transactional(readOnly = true)
    public OpenGapsPageResponse listOpenGaps(GapSeverity severity, String q, int page, int size) {
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        List<ComplianceControl> allOpen = controls.findAll().stream()
                .filter(c -> c.getStatus() != ComplianceStatus.COMPLIANT)
                .sorted(Comparator
                        .comparingInt((ComplianceControl c) -> c.getSeverity().rank()).reversed()
                        .thenComparing(ComplianceControl::getTargetClosureDate,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(ComplianceControl::getId))
                .toList();

        long critical = allOpen.stream().filter(c -> c.getSeverity() == GapSeverity.CRITICAL).count();
        long high = allOpen.stream().filter(c -> c.getSeverity() == GapSeverity.HIGH).count();
        long medium = allOpen.stream().filter(c -> c.getSeverity() == GapSeverity.MEDIUM).count();
        long low = allOpen.stream().filter(c -> c.getSeverity() == GapSeverity.LOW).count();
        long overdue = allOpen.stream()
                .filter(c -> c.getTargetClosureDate() != null && c.getTargetClosureDate().isBefore(today))
                .count();

        List<ComplianceControl> filtered = allOpen.stream()
                .filter(c -> severity == null || c.getSeverity() == severity)
                .filter(c -> needle.isEmpty() || matchesSearch(c, needle))
                .toList();

        Map<Long, Long> evCounts = evidenceCountMap();
        int total = filtered.size();
        int from = Math.min(safePage * safeSize, total);
        int to = Math.min(from + safeSize, total);
        List<ControlResponse> content = filtered.subList(from, to).stream()
                .map(c -> toControlResponse(c, evCounts.getOrDefault(c.getId(), 0L)))
                .toList();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / safeSize);

        return new OpenGapsPageResponse(
                allOpen.size(), critical, high, medium, low, overdue,
                content, safePage, safeSize, total, totalPages);
    }

    @Transactional
    public ControlResponse markRemediated(String actorEmail, long id) {
        ComplianceControl c = findControl(id);
        User actor = findActor(actorEmail);
        Instant now = Instant.now();
        c.setStatus(ComplianceStatus.COMPLIANT);
        c.setRemediatedAt(now);
        c.setUpdatedAt(now);
        ComplianceControl saved = controls.save(c);
        activity.record(actor, ActivityService.COMPLIANCE_GAP_REMEDIATED,
                "Marked compliance gap " + saved.getControlCode() + " as Remediated",
                saved.getTitle());
        return toControlResponse(saved, evidenceRepo.countByControlId(id));
    }

    // ─── Compliance Evidence ───────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<EvidenceResponse> listEvidence(long controlId) {
        ComplianceControl c = findControl(controlId);
        return evidenceRepo.findByControlIdOrderByCreatedAtDescIdDesc(controlId).stream()
                .map(e -> toEvidenceResponse(e, c.getControlCode()))
                .toList();
    }

    @Transactional
    public EvidenceResponse addEvidenceMetadata(String actorEmail, long controlId, EvidenceCreateRequest req) {
        ComplianceControl c = findControl(controlId);
        User actor = findActor(actorEmail);
        Instant now = Instant.now();
        EvidenceVerificationStatus vs = req.verificationStatus() != null
                ? req.verificationStatus()
                : EvidenceVerificationStatus.PENDING_REVIEW;

        ComplianceEvidence ev = new ComplianceEvidence();
        ev.setControlId(controlId);
        ev.setArtifactName(req.artifactName().trim());
        ev.setFileName(req.artifactName().trim());
        ev.setFileSizeBytes(0L);
        ev.setVerificationStatus(vs);
        ev.setNotes(trimOrNull(req.notes()));
        ev.setUploadedBy(actor == null ? null : actor.getId());
        if (vs == EvidenceVerificationStatus.VERIFIED) {
            ev.setVerifiedBy(actor == null ? null : actor.getId());
            ev.setVerifiedAt(now);
        }
        ev.setCreatedAt(now);
        ev.setUpdatedAt(now);
        ComplianceEvidence saved = evidenceRepo.save(ev);
        activity.record(actor, ActivityService.COMPLIANCE_EVIDENCE_UPLOADED,
                "Attached evidence to " + c.getControlCode(), saved.getArtifactName());
        return toEvidenceResponse(saved, c.getControlCode());
    }

    @Transactional
    public EvidenceResponse uploadEvidence(
            String actorEmail,
            long controlId,
            String artifactName,
            EvidenceVerificationStatus status,
            String notes,
            MultipartFile file) {
        ComplianceControl c = findControl(controlId);
        if (artifactName == null || artifactName.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Evidence artifact name is required");
        }
        User actor = findActor(actorEmail);
        Instant now = Instant.now();
        EvidenceVerificationStatus vs = status != null ? status : EvidenceVerificationStatus.PENDING_REVIEW;

        ComplianceEvidence ev = new ComplianceEvidence();
        ev.setControlId(controlId);
        ev.setArtifactName(artifactName.trim());
        ev.setVerificationStatus(vs);
        ev.setNotes(trimOrNull(notes));
        ev.setUploadedBy(actor == null ? null : actor.getId());
        if (vs == EvidenceVerificationStatus.VERIFIED) {
            ev.setVerifiedBy(actor == null ? null : actor.getId());
            ev.setVerifiedAt(now);
        }

        if (file != null && !file.isEmpty()) {
            if (file.getSize() > MAX_EVIDENCE_BYTES) {
                throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "Evidence file exceeds the 25MB limit");
            }
            String contentType = file.getContentType() == null
                    ? "application/octet-stream"
                    : file.getContentType().toLowerCase(Locale.ROOT);
            if (!ALLOWED_CONTENT_TYPES.contains(contentType)) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Unsupported file type. Allowed types: PDF, PNG, JPG, CSV");
            }
            String original = file.getOriginalFilename() == null ? artifactName.trim() : file.getOriginalFilename();
            String safeName = original.replaceAll("[\\\\/\\r\\n\\t]", "_");
            try {
                ev.setFileName(safeName);
                ev.setContentType(contentType);
                ev.setFileSizeBytes(file.getSize());
                ev.setFileData(file.getBytes());
            } catch (IOException ex) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Could not read uploaded evidence file");
            }
        } else {
            ev.setFileName(artifactName.trim());
            ev.setFileSizeBytes(0L);
        }

        ev.setCreatedAt(now);
        ev.setUpdatedAt(now);
        ComplianceEvidence saved = evidenceRepo.save(ev);
        activity.record(actor, ActivityService.COMPLIANCE_EVIDENCE_UPLOADED,
                "Uploaded evidence for " + c.getControlCode(), saved.getArtifactName());
        return toEvidenceResponse(saved, c.getControlCode());
    }

    @Transactional
    public EvidenceResponse updateEvidenceStatus(String actorEmail, long evidenceId, EvidenceStatusRequest req) {
        ComplianceEvidence ev = evidenceRepo.findById(evidenceId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Compliance evidence not found"));
        ComplianceControl c = findControl(ev.getControlId());
        User actor = findActor(actorEmail);
        Instant now = Instant.now();
        ev.setVerificationStatus(req.verificationStatus());
        if (req.notes() != null) {
            ev.setNotes(trimOrNull(req.notes()));
        }
        if (req.verificationStatus() == EvidenceVerificationStatus.VERIFIED) {
            ev.setVerifiedBy(actor == null ? null : actor.getId());
            ev.setVerifiedAt(now);
        } else {
            ev.setVerifiedBy(null);
            ev.setVerifiedAt(null);
        }
        ev.setUpdatedAt(now);
        return toEvidenceResponse(evidenceRepo.save(ev), c.getControlCode());
    }

    @Transactional(readOnly = true)
    public ComplianceEvidence getEvidenceWithFile(long evidenceId) {
        ComplianceEvidence ev = evidenceRepo.findById(evidenceId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Compliance evidence not found"));
        if (ev.getFileData() == null || ev.getFileData().length == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "No binary file attached to this evidence record");
        }
        return ev;
    }

    @Transactional
    public void deleteEvidence(long evidenceId) {
        ComplianceEvidence ev = evidenceRepo.findById(evidenceId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Compliance evidence not found"));
        evidenceRepo.delete(ev);
    }

    // ─── ISO <-> PCI Cross-Mapping Matrix (Tab 2) ──────────────────────────────────

    @Transactional(readOnly = true)
    public CrossMappingListResponse listCrossMappings(ComplianceStatus coverageStatus, String q) {
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        List<ComplianceCrossMapping> all = crossMappings.findAllByOrderByIdAsc();
        long compliant = all.stream().filter(m -> m.getCoverageStatus() == ComplianceStatus.COMPLIANT).count();
        long partial = all.stream().filter(m -> m.getCoverageStatus() == ComplianceStatus.PARTIAL).count();
        long nonCompliant = all.stream().filter(m -> m.getCoverageStatus() == ComplianceStatus.NON_COMPLIANT).count();
        String version = all.isEmpty() ? "2024.4" : all.get(0).getMappingVersion();

        List<CrossMappingResponse> items = all.stream()
                .filter(m -> coverageStatus == null || m.getCoverageStatus() == coverageStatus)
                .filter(m -> needle.isEmpty()
                        || containsIgnoreCase(m.getIsoControlCode(), needle)
                        || containsIgnoreCase(m.getIsoControlLabel(), needle)
                        || containsIgnoreCase(m.getPciRequirementLabel(), needle)
                        || containsIgnoreCase(m.getControlObjective(), needle)
                        || containsIgnoreCase(m.getSharedEvidenceArtifacts(), needle))
                .map(this::toCrossMappingResponse)
                .toList();

        return new CrossMappingListResponse(all.size(), compliant, partial, nonCompliant, version, items);
    }

    @Transactional
    public CrossMappingResponse createCrossMapping(String actorEmail, CrossMappingRequest req) {
        User actor = findActor(actorEmail);
        Instant now = Instant.now();
        ComplianceCrossMapping m = new ComplianceCrossMapping();
        applyCrossMapping(m, req);
        m.setCreatedBy(actor == null ? null : actor.getId());
        m.setCreatedAt(now);
        m.setUpdatedAt(now);
        return toCrossMappingResponse(crossMappings.save(m));
    }

    @Transactional
    public CrossMappingResponse updateCrossMapping(long id, CrossMappingRequest req) {
        ComplianceCrossMapping m = crossMappings.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Cross-mapping not found"));
        applyCrossMapping(m, req);
        m.setUpdatedAt(Instant.now());
        return toCrossMappingResponse(crossMappings.save(m));
    }

    @Transactional
    public void deleteCrossMapping(long id) {
        if (!crossMappings.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Cross-mapping not found");
        }
        crossMappings.deleteById(id);
    }

    // ─── Audit Readiness Checklist (Tab 4) ─────────────────────────────────────────

    @Transactional(readOnly = true)
    public ChecklistResponse getChecklist() {
        List<ComplianceChecklistItem> all = checklistRepo.findAllByOrderByCategoryAscDisplayOrderAscIdAsc();
        long completedTotal = all.stream().filter(ComplianceChecklistItem::isCompleted).count();
        int pct = all.isEmpty() ? 0 : (int) Math.round(completedTotal * 100.0 / all.size());

        List<ChecklistCategoryGroup> groups = new ArrayList<>();
        for (ChecklistCategory cat : ChecklistCategory.values()) {
            List<ChecklistItemResponse> items = all.stream()
                    .filter(i -> i.getCategory() == cat)
                    .map(this::toChecklistItemResponse)
                    .toList();
            long done = items.stream().filter(ChecklistItemResponse::completed).count();
            groups.add(new ChecklistCategoryGroup(cat, cat.label(), done, items.size(), items));
        }
        return new ChecklistResponse(pct, completedTotal, all.size(), groups);
    }

    @Transactional
    public ChecklistItemResponse createChecklistItem(ChecklistItemCreateRequest req) {
        Instant now = Instant.now();
        ComplianceChecklistItem item = new ComplianceChecklistItem();
        item.setCategory(req.category());
        item.setTitle(req.title().trim());
        item.setCompleted(false);
        item.setDisplayOrder(req.displayOrder() == null ? 0 : req.displayOrder());
        item.setCreatedAt(now);
        item.setUpdatedAt(now);
        return toChecklistItemResponse(checklistRepo.save(item));
    }

    @Transactional
    public ChecklistToggleResponse toggleChecklistItem(String actorEmail, long id, boolean completed) {
        ComplianceChecklistItem item = checklistRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Checklist item not found"));
        User actor = findActor(actorEmail);
        Instant now = Instant.now();
        item.setCompleted(completed);
        if (completed) {
            item.setCompletedBy(actor != null ? actor.getFullName() : actorEmail);
            item.setCompletedAt(now);
        } else {
            item.setCompletedBy(null);
            item.setCompletedAt(null);
        }
        item.setUpdatedAt(now);
        ComplianceChecklistItem saved = checklistRepo.save(item);

        List<ComplianceChecklistItem> all = checklistRepo.findAll();
        long done = all.stream().filter(ComplianceChecklistItem::isCompleted).count();
        int pct = all.isEmpty() ? 0 : (int) Math.round(done * 100.0 / all.size());

        return new ChecklistToggleResponse(toChecklistItemResponse(saved), pct, done, all.size());
    }

    @Transactional
    public void deleteChecklistItem(long id) {
        if (!checklistRepo.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Checklist item not found");
        }
        checklistRepo.deleteById(id);
    }

    // ─── AI Gap Mapper ─────────────────────────────────────────────────────────────

    @Transactional
    public AiGapMapperRunResponse runAiGapMapper() {
        List<ComplianceControl> allControls = controls.findAll();
        List<ComplianceEvidence> allEvidence = evidenceRepo.findAll();

        // Resolve existing active alerts before generating fresh findings
        List<ComplianceAiAlert> existing = alertRepo.findByResolvedFalseOrderByCreatedAtDescIdDesc();
        for (ComplianceAiAlert a : existing) {
            a.setResolved(true);
        }
        alertRepo.saveAll(existing);

        Map<Long, List<ComplianceEvidence>> evByControl = new HashMap<>();
        for (ComplianceEvidence ev : allEvidence) {
            evByControl.computeIfAbsent(ev.getControlId(), k -> new ArrayList<>()).add(ev);
        }

        Instant now = Instant.now();
        List<ComplianceAiAlert> generated = new ArrayList<>();

        for (ComplianceControl c : allControls) {
            if (c.getLinkedCveId() != null && !c.getLinkedCveId().isBlank()
                    && (c.getStatus() != ComplianceStatus.COMPLIANT || c.getSeverity() == GapSeverity.CRITICAL)) {
                ComplianceAiAlert alert = new ComplianceAiAlert();
                alert.setAlertType(AiAlertType.CVE_VIOLATION);
                alert.setSeverity(c.getSeverity() == GapSeverity.CRITICAL
                        ? AiAlertSeverity.CRITICAL
                        : AiAlertSeverity.HIGH);
                alert.setTitle("[CVE Violation] " + c.getControlCode());
                String assetNote = c.getLinkedAssets() != null && !c.getLinkedAssets().isBlank()
                        ? " on " + c.getLinkedAssets()
                        : "";
                alert.setMessage("Impacted by " + c.getLinkedCveId() + assetNote
                        + ". Click to inspect gap & CAP.");
                alert.setControlId(c.getId());
                alert.setControlCode(c.getControlCode());
                alert.setResolved(false);
                alert.setCreatedAt(now);
                generated.add(alert);
            }

            List<ComplianceEvidence> cEv = evByControl.getOrDefault(c.getId(), List.of());
            long unverified = cEv.stream()
                    .filter(e -> e.getVerificationStatus() != EvidenceVerificationStatus.VERIFIED)
                    .count();
            if (unverified > 0) {
                ComplianceAiAlert alert = new ComplianceAiAlert();
                alert.setAlertType(AiAlertType.AI_EVIDENCE_ALERT);
                alert.setSeverity(AiAlertSeverity.MEDIUM);
                alert.setTitle("[AI Evidence Alert] " + c.getControlCode());
                alert.setMessage(unverified + " evidence artifact(s) for " + c.getControlCode()
                        + " require verification before auditor review.");
                alert.setControlId(c.getId());
                alert.setControlCode(c.getControlCode());
                alert.setResolved(false);
                alert.setCreatedAt(now);
                generated.add(alert);
            }
        }

        long openCount = allControls.stream().filter(c -> c.getStatus() != ComplianceStatus.COMPLIANT).count();
        if (openCount > 0) {
            ComplianceAiAlert milestone = new ComplianceAiAlert();
            milestone.setAlertType(AiAlertType.AUDIT_MILESTONE);
            milestone.setSeverity(AiAlertSeverity.INFO);
            milestone.setTitle("[Audit Milestone] ISO 27001 & PCI-DSS Audit Readiness");
            milestone.setMessage(openCount + " open compliance gap(s) require CAP closure prior to auditor review.");
            milestone.setResolved(false);
            milestone.setCreatedAt(now);
            generated.add(milestone);
        }

        List<ComplianceAiAlert> saved = alertRepo.saveAll(generated);
        return new AiGapMapperRunResponse(
                allControls.size(),
                saved.size(),
                saved.stream().map(this::toAlertResponse).toList());
    }

    // ─── CSV Export ────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public String exportCsv() {
        Map<Long, Long> evCounts = evidenceCountMap();
        StringBuilder sb = new StringBuilder();
        sb.append("Control ID,Framework,Title,Domain,Status,Gap Severity,Linked Risk,Linked CVE,Linked Assets,Business Service,CAP Task,Target Closure,Evidence Count,Owner\n");
        for (ComplianceControl c : controls.findAllByOrderByUpdatedAtDescIdDesc()) {
            sb.append(csv(c.getControlCode())).append(',')
                    .append(csv(c.getFramework().label())).append(',')
                    .append(csv(c.getTitle())).append(',')
                    .append(csv(c.getDomain())).append(',')
                    .append(csv(c.getStatus().label())).append(',')
                    .append(csv(c.getSeverity().label())).append(',')
                    .append(csv(c.getLinkedRiskCode())).append(',')
                    .append(csv(c.getLinkedCveId())).append(',')
                    .append(csv(c.getLinkedAssets())).append(',')
                    .append(csv(c.getBusinessServiceName())).append(',')
                    .append(csv(c.getCapTaskCode())).append(',')
                    .append(csv(c.getTargetClosureDate() == null ? "" : c.getTargetClosureDate().toString())).append(',')
                    .append(evCounts.getOrDefault(c.getId(), 0L)).append(',')
                    .append(csv(c.getOwner())).append('\n');
        }
        return sb.toString();
    }

    // ─── Helpers ───────────────────────────────────────────────────────────────────

    private void applyControlRequest(ComplianceControl c, ControlRequest req, String normalizedCode) {
        c.setControlCode(normalizedCode);
        c.setFramework(req.framework());
        c.setTitle(req.title().trim());
        c.setDomain(req.domain().trim());
        ThemeGroup tg = req.themeGroup() != null
                ? req.themeGroup()
                : ThemeGroup.infer(req.framework(), req.domain(), normalizedCode);
        if (tg.framework() != req.framework()) {
            tg = ThemeGroup.infer(req.framework(), req.domain(), normalizedCode);
        }
        c.setThemeGroup(tg);
        c.setStatus(req.status());
        c.setSeverity(req.severity());
        c.setOwner(trimOrNull(req.owner()));
        c.setLinkedRiskCode(trimOrNull(req.linkedRiskCode()));
        c.setLinkedCveId(trimOrNull(req.linkedCveId()));
        c.setLinkedAssets(trimOrNull(req.linkedAssets()));

        if (req.businessServiceId() != null) {
            BusinessService bs = businessServices.findById(req.businessServiceId())
                    .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Referenced business service not found"));
            c.setBusinessServiceId(bs.getId());
            c.setBusinessServiceName(
                    req.businessServiceName() != null && !req.businessServiceName().isBlank()
                            ? req.businessServiceName().trim()
                            : bs.getName());
        } else {
            c.setBusinessServiceId(null);
            c.setBusinessServiceName(trimOrNull(req.businessServiceName()));
        }
        c.setGapDescription(trimOrNull(req.gapDescription()));
        c.setCapTaskCode(trimOrNull(req.capTaskCode()));
        c.setTargetClosureDate(req.targetClosureDate());
    }

    private void applyCrossMapping(ComplianceCrossMapping m, CrossMappingRequest req) {
        m.setIsoControlCode(req.isoControlCode().trim());
        m.setIsoControlLabel(req.isoControlLabel().trim());
        m.setPciRequirementLabel(req.pciRequirementLabel().trim());
        m.setControlObjective(req.controlObjective().trim());
        m.setSharedEvidenceArtifacts(req.sharedEvidenceArtifacts().trim());
        m.setCoverageStatus(req.coverageStatus());
        m.setMappingVersion(req.mappingVersion() != null && !req.mappingVersion().isBlank()
                ? req.mappingVersion().trim()
                : "2024.4");
    }

    private ComplianceControl findControl(long id) {
        return controls.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Compliance control not found"));
    }

    private User findActor(String email) {
        return email == null ? null : users.findByEmail(email).orElse(null);
    }

    private Map<Long, Long> evidenceCountMap() {
        Map<Long, Long> counts = new HashMap<>();
        for (ComplianceEvidence ev : evidenceRepo.findAll()) {
            counts.merge(ev.getControlId(), 1L, Long::sum);
        }
        return counts;
    }

    /** Weighted score: COMPLIANT = 1.0, PARTIAL = 0.5, NON_COMPLIANT = 0.0. */
    private static int compliancePercentage(List<ComplianceControl> list) {
        if (list.isEmpty()) {
            return 0;
        }
        double points = 0.0;
        for (ComplianceControl c : list) {
            if (c.getStatus() == ComplianceStatus.COMPLIANT) {
                points += 1.0;
            } else if (c.getStatus() == ComplianceStatus.PARTIAL) {
                points += 0.5;
            }
        }
        return (int) Math.round(points * 100.0 / list.size());
    }

    private static boolean matchesSearch(ComplianceControl c, String needle) {
        return containsIgnoreCase(c.getControlCode(), needle)
                || containsIgnoreCase(c.getTitle(), needle)
                || containsIgnoreCase(c.getDomain(), needle)
                || containsIgnoreCase(c.getOwner(), needle)
                || containsIgnoreCase(c.getLinkedRiskCode(), needle)
                || containsIgnoreCase(c.getLinkedCveId(), needle)
                || containsIgnoreCase(c.getLinkedAssets(), needle)
                || containsIgnoreCase(c.getBusinessServiceName(), needle)
                || containsIgnoreCase(c.getCapTaskCode(), needle)
                || containsIgnoreCase(c.getGapDescription(), needle);
    }

    private static boolean containsIgnoreCase(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private static String trimOrNull(String value) {
        if (value == null) return null;
        String t = value.trim();
        return t.isEmpty() ? null : t;
    }

    private static String csv(String value) {
        if (value == null) return "";
        String s = value;
        if (!s.isEmpty() && ("=+-@\t\r".indexOf(s.charAt(0)) >= 0)) {
            s = "'" + s;
        }
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    private ControlResponse toControlResponse(ComplianceControl c, long evCount) {
        return new ControlResponse(
                c.getId(),
                c.getControlCode(),
                c.getFramework(),
                c.getFramework().label(),
                c.getTitle(),
                c.getDomain(),
                c.getThemeGroup(),
                c.getThemeGroup().label(),
                c.getStatus(),
                c.getStatus().label(),
                c.getSeverity(),
                c.getSeverity().label(),
                c.getOwner(),
                c.getLinkedRiskCode(),
                c.getLinkedCveId(),
                c.getLinkedAssets(),
                c.getBusinessServiceId(),
                c.getBusinessServiceName(),
                c.getGapDescription(),
                c.getCapTaskCode(),
                c.getTargetClosureDate(),
                c.getRemediatedAt(),
                evCount,
                c.getCreatedAt(),
                c.getUpdatedAt());
    }

    private EvidenceResponse toEvidenceResponse(ComplianceEvidence e, String controlCode) {
        return new EvidenceResponse(
                e.getId(),
                e.getControlId(),
                controlCode,
                e.getArtifactName(),
                e.getFileName(),
                e.getContentType(),
                e.getFileSizeBytes(),
                e.getFileSizeBytes() > 0,
                e.getVerificationStatus(),
                e.getVerificationStatus().label(),
                e.getVerifiedAt(),
                e.getNotes(),
                e.getCreatedAt());
    }

    private CrossMappingResponse toCrossMappingResponse(ComplianceCrossMapping m) {
        return new CrossMappingResponse(
                m.getId(),
                m.getIsoControlCode(),
                m.getIsoControlLabel(),
                m.getPciRequirementLabel(),
                m.getControlObjective(),
                m.getSharedEvidenceArtifacts(),
                m.getCoverageStatus(),
                m.getCoverageStatus().label(),
                m.getMappingVersion(),
                m.getUpdatedAt());
    }

    private ChecklistItemResponse toChecklistItemResponse(ComplianceChecklistItem i) {
        return new ChecklistItemResponse(
                i.getId(),
                i.getCategory(),
                i.getCategory().label(),
                i.getTitle(),
                i.isCompleted(),
                i.getCompletedBy(),
                i.getCompletedAt(),
                i.getDisplayOrder());
    }

    private AiAlertResponse toAlertResponse(ComplianceAiAlert a) {
        return new AiAlertResponse(
                a.getId(),
                a.getAlertType(),
                a.getSeverity(),
                a.getTitle(),
                a.getMessage(),
                a.getControlId(),
                a.getControlCode(),
                a.isResolved(),
                a.getCreatedAt());
    }
}
