package com.nextrisk.remediation.service;

import com.nextrisk.activity.ActivityService;
import com.nextrisk.auth.entity.User;
import com.nextrisk.auth.repository.UserRepository;
import com.nextrisk.common.ApiException;
import com.nextrisk.remediation.RemediationEnums.CapPriority;
import com.nextrisk.remediation.RemediationEnums.CapStage;
import com.nextrisk.remediation.RemediationEnums.TriggerSource;
import com.nextrisk.remediation.dto.RemediationDtos.AiPrioritizedItem;
import com.nextrisk.remediation.dto.RemediationDtos.AiPrioritizerResponse;
import com.nextrisk.remediation.dto.RemediationDtos.AutoEscalateResponse;
import com.nextrisk.remediation.dto.RemediationDtos.CapCreateRequest;
import com.nextrisk.remediation.dto.RemediationDtos.CapDetailResponse;
import com.nextrisk.remediation.dto.RemediationDtos.CapOverviewResponse;
import com.nextrisk.remediation.dto.RemediationDtos.CapPageResponse;
import com.nextrisk.remediation.dto.RemediationDtos.CapSummaryResponse;
import com.nextrisk.remediation.dto.RemediationDtos.CapUpdateRequest;
import com.nextrisk.remediation.dto.RemediationDtos.CountPctBucket;
import com.nextrisk.remediation.dto.RemediationDtos.EvidenceAttachRequest;
import com.nextrisk.remediation.dto.RemediationDtos.EvidenceResponse;
import com.nextrisk.remediation.dto.RemediationDtos.KanbanColumnResponse;
import com.nextrisk.remediation.dto.RemediationDtos.MilestoneCreateRequest;
import com.nextrisk.remediation.dto.RemediationDtos.MilestoneResponse;
import com.nextrisk.remediation.dto.RemediationDtos.MilestoneToggleRequest;
import com.nextrisk.remediation.dto.RemediationDtos.RejectCapRequest;
import com.nextrisk.remediation.dto.RemediationDtos.StageTransitionRequest;
import com.nextrisk.remediation.dto.RemediationDtos.TraceabilityRowResponse;
import com.nextrisk.remediation.dto.RemediationDtos.TraceabilityTabResponse;
import com.nextrisk.remediation.dto.RemediationDtos.VerificationQueueItemResponse;
import com.nextrisk.remediation.dto.RemediationDtos.WatchlistAlert;
import com.nextrisk.remediation.entity.RemediationCap;
import com.nextrisk.remediation.entity.RemediationCapEvidence;
import com.nextrisk.remediation.entity.RemediationCapMilestone;
import com.nextrisk.remediation.repository.RemediationCapEvidenceRepository;
import com.nextrisk.remediation.repository.RemediationCapMilestoneRepository;
import com.nextrisk.remediation.repository.RemediationCapRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RemediationCapService {

    private static final Pattern CODE_NUM_PATTERN = Pattern.compile("(\\d+)$");

    private final RemediationCapRepository caps;
    private final RemediationCapMilestoneRepository milestones;
    private final RemediationCapEvidenceRepository evidenceRepo;
    private final UserRepository users;
    private final ActivityService activity;

    public RemediationCapService(
            RemediationCapRepository caps,
            RemediationCapMilestoneRepository milestones,
            RemediationCapEvidenceRepository evidenceRepo,
            UserRepository users,
            ActivityService activity) {
        this.caps = caps;
        this.milestones = milestones;
        this.evidenceRepo = evidenceRepo;
        this.users = users;
        this.activity = activity;
    }

    @Transactional
    public CapOverviewResponse overview() {
        ensureSeeded();
        List<RemediationCap> all = caps.findAllByOrderByCapCodeDesc();
        long total = all.size();
        List<RemediationCap> openCaps = all.stream()
                .filter(c -> c.getStage() != CapStage.VERIFIED_CLOSED)
                .toList();

        long active = openCaps.size();
        long breached = openCaps.stream().filter(RemediationCap::isSlaBreached).count();
        long criticalOpen = openCaps.stream().filter(c -> c.getPriority() == CapPriority.CRITICAL).count();
        long highOpen = openCaps.stream().filter(c -> c.getPriority() == CapPriority.HIGH).count();
        long mediumOpen = openCaps.stream().filter(c -> c.getPriority() == CapPriority.MEDIUM).count();
        long lowOpen = openCaps.stream().filter(c -> c.getPriority() == CapPriority.LOW).count();
        long pendingVer = all.stream().filter(c -> c.getStage() == CapStage.PENDING_VERIFICATION).count();
        long closed = all.stream().filter(c -> c.getStage() == CapStage.VERIFIED_CLOSED).count();
        long assigned = all.stream().filter(c -> c.getStage() == CapStage.ASSIGNED_PLANNED).count();
        long inRem = all.stream().filter(c -> c.getStage() == CapStage.IN_REMEDIATION).count();

        int closureRate = pct(closed, total);
        int onTimeSla = total == 0 ? 100 : pct(total - breached, total);

        List<CountPctBucket> pipeline = List.of(
                new CountPctBucket("ASSIGNED_PLANNED", "Assigned & Planned", assigned, pct(assigned, total)),
                new CountPctBucket("IN_REMEDIATION", "In Remediation", inRem, pct(inRem, total)),
                new CountPctBucket("PENDING_VERIFICATION", "Pending Verification", pendingVer, pct(pendingVer, total)),
                new CountPctBucket("SLA_BREACHED", "SLA Breached / Escalated", breached, pct(breached, total)),
                new CountPctBucket("VERIFIED_CLOSED", "Verified & Closed", closed, pct(closed, total)));

        List<CountPctBucket> sourceMix = Arrays.stream(TriggerSource.values())
                .map(src -> {
                    long cnt = all.stream().filter(c -> c.getTriggerSource() == src).count();
                    return new CountPctBucket(src.name(), src.getLabel(), cnt, pct(cnt, total));
                })
                .toList();

        List<WatchlistAlert> watchlist = buildWatchlist(openCaps);

        return new CapOverviewResponse(
                active,
                breached,
                criticalOpen + highOpen,
                criticalOpen,
                highOpen,
                mediumOpen,
                lowOpen,
                pendingVer,
                closed,
                closureRate,
                11.4,
                onTimeSla,
                pipeline,
                sourceMix,
                watchlist);
    }

    @Transactional
    public CapPageResponse listCaps(
            String search,
            TriggerSource source,
            String framework,
            CapPriority priority,
            CapStage stage,
            int page,
            int size) {
        ensureSeeded();
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        String q = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        String fw = framework == null ? "" : framework.trim().toUpperCase(Locale.ROOT);

        List<RemediationCap> filtered = caps.findAllByOrderByCapCodeDesc().stream()
                .filter(c -> source == null || c.getTriggerSource() == source)
                .filter(c -> priority == null || c.getPriority() == priority)
                .filter(c -> stage == null || c.getStage() == stage)
                .filter(c -> matchesFramework(c, fw))
                .filter(c -> q.isEmpty() || matchesSearch(c, q))
                .toList();

        long totalElements = filtered.size();
        int totalPages = totalElements == 0 ? 1 : (int) Math.ceil(totalElements / (double) safeSize);
        int from = Math.min(safePage * safeSize, filtered.size());
        int to = Math.min(from + safeSize, filtered.size());

        List<CapSummaryResponse> content = filtered.subList(from, to).stream()
                .map(this::toSummary)
                .toList();
        return new CapPageResponse(content, safePage, safeSize, totalElements, totalPages);
    }

    @Transactional
    public CapDetailResponse getCap(Long id) {
        ensureSeeded();
        return toDetail(findCap(id));
    }

    @Transactional
    public CapDetailResponse createCap(Long actorId, CapCreateRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        RemediationCap c = new RemediationCap();
        c.setCapCode(nextCapCode());
        c.setTitle(req.title().trim());
        c.setRootCauseNotes(req.rootCauseNotes() == null ? "" : req.rootCauseNotes().trim());
        c.setTriggerSource(req.triggerSource());
        c.setLinkedTriggerId(req.linkedTriggerId() == null ? "" : req.linkedTriggerId().trim());
        c.setLinkedRiskCode(req.linkedRiskCode() == null ? "" : req.linkedRiskCode().trim());
        c.setAffectedAsset(req.affectedAsset() == null ? "" : req.affectedAsset().trim());
        c.setBusinessService(req.businessService() == null ? "" : req.businessService().trim());
        c.setOwner(req.owner().trim());
        c.setPriority(req.priority());
        c.setStage(CapStage.ASSIGNED_PLANNED);
        c.setDueDate(req.dueDate());
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        int delta = (int) (req.dueDate().toEpochDay() - today.toEpochDay());
        c.setSlaDaysDelta(delta);
        c.setSlaBreached(delta < 0);
        c.setProgressPct(0);
        applyMappedControls(c, req.mappedControls());
        c.setAiPriorityScore(computeAiScore(req.priority(), delta < 0));
        c.setResidualRiskImpact("Reduces residual exposure upon verified remediation");

        RemediationCap saved = caps.save(c);

        List<String> msTitles = (req.milestones() != null && !req.milestones().isEmpty())
                ? req.milestones()
                : List.of(
                        "Confirm root cause & containment plan",
                        "Implement technical remediation change",
                        "Upload rescan / verification evidence for GRC QA");
        int order = 1;
        for (String t : msTitles) {
            if (t == null || t.isBlank()) {
                continue;
            }
            RemediationCapMilestone m = new RemediationCapMilestone();
            m.setCap(saved);
            m.setSortOrder(order++);
            m.setTitle(t.trim());
            m.setCompleted(false);
            milestones.save(m);
        }

        activity.record(actor, ActivityService.REMEDIATION_CAP_UPDATED,
                "Created CAP " + saved.getCapCode(),
                saved.getTitle() + " (" + saved.getPriority().getLabel() + ")");
        return toDetail(saved);
    }

    @Transactional
    public CapDetailResponse updateCap(Long actorId, Long id, CapUpdateRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        RemediationCap c = findCap(id);
        if (req.title() != null && !req.title().isBlank()) {
            c.setTitle(req.title().trim());
        }
        c.setOwner(req.owner().trim());
        c.setPriority(req.priority());
        c.setDueDate(req.dueDate());
        if (req.rootCauseNotes() != null) {
            c.setRootCauseNotes(req.rootCauseNotes().trim());
        }
        if (req.mappedControls() != null) {
            applyMappedControls(c, req.mappedControls());
        }
        if (req.rescanAuditSummary() != null) {
            c.setRescanAuditSummary(req.rescanAuditSummary().trim());
        }
        c.setAiPriorityScore(computeAiScore(c.getPriority(), c.isSlaBreached()));
        RemediationCap saved = caps.save(c);

        activity.record(actor, ActivityService.REMEDIATION_CAP_UPDATED,
                "Updated CAP " + saved.getCapCode(), saved.getTitle());
        return toDetail(saved);
    }

    @Transactional
    public void deleteCap(Long actorId, Long id) {
        ensureSeeded();
        User actor = loadActor(actorId);
        RemediationCap c = findCap(id);
        String code = c.getCapCode();
        String title = c.getTitle();
        caps.delete(c);
        activity.record(actor, ActivityService.REMEDIATION_CAP_UPDATED,
                "Deleted CAP " + code, title);
    }

    @Transactional
    public CapDetailResponse transitionStage(Long actorId, Long id, StageTransitionRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        RemediationCap c = findCap(id);
        c.setStage(req.stage());
        if (req.stage() == CapStage.VERIFIED_CLOSED) {
            c.setProgressPct(100);
            c.setSlaBreached(false);
            c.setClosedAt(Instant.now());
        } else {
            c.setClosedAt(null);
        }
        if (req.note() != null && !req.note().isBlank()) {
            c.setRescanAuditSummary(req.note().trim());
        }
        RemediationCap saved = caps.save(c);
        activity.record(actor, ActivityService.REMEDIATION_CAP_UPDATED,
                "Moved " + saved.getCapCode() + " to " + req.stage().getLabel(), saved.getTitle());
        return toDetail(saved);
    }

    @Transactional
    public CapDetailResponse advanceStage(Long actorId, Long id) {
        ensureSeeded();
        RemediationCap c = findCap(id);
        CapStage next = c.getStage().next();
        return transitionStage(actorId, id, new StageTransitionRequest(next, null));
    }

    @Transactional
    public CapDetailResponse toggleMilestone(Long actorId, Long capId, Long milestoneId, MilestoneToggleRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        RemediationCap c = findCap(capId);
        RemediationCapMilestone m = milestones.findById(milestoneId)
                .filter(item -> item.getCap().getId().equals(capId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Milestone not found"));
        m.setCompleted(req.completed());
        m.setCompletedAt(req.completed() ? Instant.now() : null);
        milestones.save(m);

        recalculateProgress(c);
        RemediationCap saved = caps.save(c);
        activity.record(actor, ActivityService.REMEDIATION_CAP_UPDATED,
                "Updated milestone on " + saved.getCapCode(),
                m.getTitle() + " (" + saved.getProgressPct() + "%)");
        return toDetail(saved);
    }

    @Transactional
    public CapDetailResponse addMilestone(Long actorId, Long capId, MilestoneCreateRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        RemediationCap c = findCap(capId);
        List<RemediationCapMilestone> existing = milestones.findByCapIdOrderBySortOrderAscIdAsc(capId);
        RemediationCapMilestone m = new RemediationCapMilestone();
        m.setCap(c);
        m.setSortOrder(existing.size() + 1);
        m.setTitle(req.title().trim());
        m.setCompleted(false);
        milestones.save(m);

        recalculateProgress(c);
        RemediationCap saved = caps.save(c);
        activity.record(actor, ActivityService.REMEDIATION_CAP_UPDATED,
                "Added milestone to " + saved.getCapCode(), m.getTitle());
        return toDetail(saved);
    }

    @Transactional
    public CapDetailResponse attachEvidence(Long actorId, Long capId, EvidenceAttachRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        RemediationCap c = findCap(capId);
        RemediationCapEvidence ev = new RemediationCapEvidence();
        ev.setCap(c);
        String code = (req.evidenceCode() != null && !req.evidenceCode().isBlank())
                ? req.evidenceCode().trim().toUpperCase(Locale.ROOT)
                : nextEvidenceCode();
        ev.setEvidenceCode(code);
        ev.setArtifactName(req.artifactName().trim());
        ev.setFileType(req.fileType() == null || req.fileType().isBlank() ? "PDF" : req.fileType().trim().toUpperCase(Locale.ROOT));
        ev.setUploadedBy(actor == null ? c.getOwner() : actor.getFullName());
        evidenceRepo.save(ev);

        activity.record(actor, ActivityService.REMEDIATION_CAP_UPDATED,
                "Attached evidence " + code + " to " + c.getCapCode(),
                ev.getArtifactName());
        return toDetail(c);
    }

    @Transactional
    public CapDetailResponse verifyAndClose(Long actorId, Long id) {
        ensureSeeded();
        User actor = loadActor(actorId);
        RemediationCap c = findCap(id);
        c.setStage(CapStage.VERIFIED_CLOSED);
        c.setProgressPct(100);
        c.setSlaBreached(false);
        c.setClosedAt(Instant.now());
        if (c.getRescanAuditSummary() == null || c.getRescanAuditSummary().isBlank()) {
            c.setRescanAuditSummary("Verified & Closed by GRC QA (" + (actor == null ? "GRC QA" : actor.getFullName()) + ").");
        }
        for (RemediationCapMilestone m : milestones.findByCapIdOrderBySortOrderAscIdAsc(id)) {
            if (!m.isCompleted()) {
                m.setCompleted(true);
                m.setCompletedAt(Instant.now());
                milestones.save(m);
            }
        }
        RemediationCap saved = caps.save(c);
        activity.record(actor, ActivityService.REMEDIATION_CAP_UPDATED,
                "Verified & closed " + saved.getCapCode(), saved.getTitle());
        return toDetail(saved);
    }

    @Transactional
    public CapDetailResponse rejectAndReturn(Long actorId, Long id, RejectCapRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        RemediationCap c = findCap(id);
        c.setStage(CapStage.IN_REMEDIATION);
        c.setClosedAt(null);
        String reason = (req != null && req.reason() != null && !req.reason().isBlank())
                ? req.reason().trim()
                : "Evidence insufficient — returned to owner for additional remediation proof.";
        c.setRescanAuditSummary("Rejected by GRC QA: " + reason);
        RemediationCap saved = caps.save(c);
        activity.record(actor, ActivityService.REMEDIATION_CAP_UPDATED,
                "Rejected verification for " + saved.getCapCode(), reason);
        return toDetail(saved);
    }

    @Transactional
    public CapDetailResponse escalateSla(Long actorId, Long id) {
        ensureSeeded();
        User actor = loadActor(actorId);
        RemediationCap c = findCap(id);
        c.setEscalated(true);
        c.setEscalatedAt(Instant.now());
        RemediationCap saved = caps.save(c);
        activity.record(actor, ActivityService.REMEDIATION_CAP_UPDATED,
                "Escalated SLA for " + saved.getCapCode(),
                saved.getTitle() + " (Owner: " + saved.getOwner() + ")");
        return toDetail(saved);
    }

    @Transactional
    public String generateCapBriefMarkdown(Long id) {
        ensureSeeded();
        RemediationCap c = findCap(id);
        List<RemediationCapMilestone> ms = milestones.findByCapIdOrderBySortOrderAscIdAsc(id);
        List<RemediationCapEvidence> evs = evidenceRepo.findByCapIdOrderByUploadedAtDescIdDesc(id);
        StringBuilder md = new StringBuilder();
        md.append("# ").append(c.getCapCode()).append(" — ").append(c.getTitle()).append("\n\n");
        md.append("- **Priority:** ").append(c.getPriority().getLabel()).append("\n");
        md.append("- **Stage:** ").append(c.getStage().getLabel()).append(" (").append(c.getProgressPct()).append("% complete)\n");
        md.append("- **Owner:** ").append(c.getOwner()).append("\n");
        md.append("- **Due Date / SLA:** ").append(c.getDueDate()).append(" (").append(formatSlaStatus(c)).append(")\n");
        md.append("- **Trigger Source:** ").append(c.getTriggerSource().getLabel())
                .append(" (`").append(c.getLinkedTriggerId()).append("`)\n");
        md.append("- **Affected Asset / Service:** ").append(c.getAffectedAsset())
                .append(" — ").append(c.getBusinessService()).append("\n");
        md.append("- **Mapped Controls:** ISO: ").append(String.join(", ", splitCsv(c.getIsoControls())))
                .append(" | PCI: ").append(String.join(", ", splitCsv(c.getPciRequirements()))).append("\n\n");

        md.append("## Root Cause & Remediation Plan\n\n")
                .append(c.getRootCauseNotes() == null ? "N/A" : c.getRootCauseNotes()).append("\n\n");

        md.append("## Milestones Checklist\n\n");
        for (RemediationCapMilestone m : ms) {
            md.append("- [").append(m.isCompleted() ? "x" : " ").append("] ").append(m.getTitle()).append("\n");
        }
        md.append("\n## Verification Evidence\n\n");
        if (evs.isEmpty()) {
            md.append("- Pending evidence upload\n");
        } else {
            for (RemediationCapEvidence e : evs) {
                md.append("- **").append(e.getEvidenceCode()).append("** — ")
                        .append(e.getArtifactName()).append(" (").append(e.getFileType()).append(")\n");
            }
        }
        if (c.getRescanAuditSummary() != null && !c.getRescanAuditSummary().isBlank()) {
            md.append("\n## Rescan / Audit Test Summary\n\n").append(c.getRescanAuditSummary()).append("\n");
        }
        return md.toString();
    }

    @Transactional
    public List<KanbanColumnResponse> kanbanBoard() {
        ensureSeeded();
        List<RemediationCap> all = caps.findAllByOrderByCapCodeDesc();
        return Arrays.stream(CapStage.values())
                .map(stage -> {
                    List<CapSummaryResponse> items = all.stream()
                            .filter(c -> c.getStage() == stage)
                            .map(this::toSummary)
                            .toList();
                    return new KanbanColumnResponse(stage, stage.getLabel(), items.size(), items);
                })
                .toList();
    }

    @Transactional
    public List<VerificationQueueItemResponse> verificationQueue() {
        ensureSeeded();
        return caps.findAllByOrderByCapCodeDesc().stream()
                .filter(c -> c.getStage() == CapStage.PENDING_VERIFICATION || c.getStage() == CapStage.VERIFIED_CLOSED)
                .map(c -> new VerificationQueueItemResponse(
                        c.getId(),
                        c.getCapCode(),
                        c.getTitle(),
                        c.getPriority(),
                        c.getPriority().getLabel(),
                        c.getStage(),
                        c.getStage().getLabel(),
                        c.getAffectedAsset(),
                        splitCsv(c.getIsoControls()),
                        splitCsv(c.getPciRequirements()),
                        evidenceRepo.findByCapIdOrderByUploadedAtDescIdDesc(c.getId()).stream()
                                .map(RemediationCapEvidence::getEvidenceCode).toList(),
                        c.getRescanAuditSummary(),
                        c.getStage() == CapStage.VERIFIED_CLOSED))
                .toList();
    }

    @Transactional
    public TraceabilityTabResponse traceability() {
        ensureSeeded();
        List<TraceabilityRowResponse> matrix = caps.findAllByOrderByCapCodeDesc().stream()
                .map(c -> new TraceabilityRowResponse(
                        c.getId(),
                        c.getCapCode(),
                        c.getLinkedTriggerId(),
                        c.getTriggerSource().getLabel(),
                        c.getAffectedAsset(),
                        c.getBusinessService(),
                        splitCsv(c.getIsoControls()),
                        splitCsv(c.getPciRequirements()),
                        evidenceRepo.findByCapIdOrderByUploadedAtDescIdDesc(c.getId()).stream()
                                .map(RemediationCapEvidence::getEvidenceCode).toList(),
                        c.getResidualRiskImpact()))
                .toList();

        List<Map<String, Object>> log = activity.recent(15).stream()
                .map(ev -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", ev.id());
                    m.put("type", ev.type());
                    m.put("title", ev.title());
                    m.put("detail", ev.detail());
                    m.put("actor", ev.actorName());
                    m.put("createdAt", ev.createdAt());
                    return m;
                })
                .toList();

        return new TraceabilityTabResponse(matrix, log);
    }

    @Transactional
    public AiPrioritizerResponse aiPrioritizer() {
        ensureSeeded();
        List<RemediationCap> open = caps.findAllByOrderByCapCodeDesc().stream()
                .filter(c -> c.getStage() != CapStage.VERIFIED_CLOSED)
                .toList();

        Map<String, Long> ownerCounts = open.stream()
                .collect(Collectors.groupingBy(RemediationCap::getOwner, Collectors.counting()));
        Map.Entry<String, Long> topOwner = ownerCounts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .orElse(Map.entry("NetSec Engineering", 2L));

        String warning = "Owner Workload Bottleneck Detected: " + topOwner.getKey()
                + " currently holds " + topOwner.getValue()
                + " active CAPs. Recommend load-balancing Medium tasks to avoid Critical SLA slippage.";

        List<RemediationCap> ranked = open.stream()
                .sorted(Comparator.comparingInt(RemediationCap::getAiPriorityScore).reversed()
                        .thenComparing(RemediationCap::isSlaBreached, Comparator.reverseOrder()))
                .limit(5)
                .toList();

        List<AiPrioritizedItem> items = new ArrayList<>();
        for (int i = 0; i < ranked.size(); i++) {
            RemediationCap c = ranked.get(i);
            items.add(new AiPrioritizedItem(
                    i + 1,
                    c.getId(),
                    c.getCapCode(),
                    c.getTitle(),
                    c.getAffectedAsset(),
                    c.getOwner(),
                    c.isSlaBreached() ? "SLA Breached" : formatSlaStatus(c),
                    c.isSlaBreached(),
                    c.getAiPriorityScore()));
        }

        return new AiPrioritizerResponse(topOwner.getKey(), topOwner.getValue(), warning, items);
    }

    @Transactional
    public AutoEscalateResponse autoEscalateOverdue(Long actorId) {
        ensureSeeded();
        User actor = loadActor(actorId);
        Instant now = Instant.now();
        List<String> codes = new ArrayList<>();
        for (RemediationCap c : caps.findAllByOrderByCapCodeDesc()) {
            if (c.getStage() != CapStage.VERIFIED_CLOSED && c.isSlaBreached()) {
                c.setEscalated(true);
                c.setEscalatedAt(now);
                caps.save(c);
                codes.add(c.getCapCode());
            }
        }
        activity.record(actor, ActivityService.REMEDIATION_CAP_UPDATED,
                "Auto-escalated " + codes.size() + " overdue CAPs",
                String.join(", ", codes));
        return new AutoEscalateResponse(
                codes.size(),
                codes,
                now,
                "Auto-escalated " + codes.size() + " SLA-breached CAP tasks to executive owners.");
    }

    @Transactional
    public String exportCsv() {
        ensureSeeded();
        StringBuilder sb = new StringBuilder();
        sb.append("CAP ID,Action Plan,Trigger Source,Linked ID,Asset,Business Service,Owner,Priority,Stage,Due Date,SLA Status,Progress %,ISO Controls,PCI Requirements\n");
        for (RemediationCap c : caps.findAllByOrderByCapCodeDesc()) {
            sb.append(csv(c.getCapCode())).append(',')
                    .append(csv(c.getTitle())).append(',')
                    .append(csv(c.getTriggerSource().getLabel())).append(',')
                    .append(csv(c.getLinkedTriggerId())).append(',')
                    .append(csv(c.getAffectedAsset())).append(',')
                    .append(csv(c.getBusinessService())).append(',')
                    .append(csv(c.getOwner())).append(',')
                    .append(csv(c.getPriority().getLabel())).append(',')
                    .append(csv(c.getStage().getLabel())).append(',')
                    .append(c.getDueDate()).append(',')
                    .append(csv(formatSlaStatus(c))).append(',')
                    .append(c.getProgressPct()).append("%,")
                    .append(csv(String.join("; ", splitCsv(c.getIsoControls())))).append(',')
                    .append(csv(String.join("; ", splitCsv(c.getPciRequirements())))).append('\n');
        }
        return sb.toString();
    }

    // --- Seed 14 realistic CAP tasks matching the 8 TRUVIA Remediation & CAP screens ---

    private void ensureSeeded() {
        if (caps.count() > 0) {
            return;
        }
        RemediationCap c14 = seedCap("CAP-014", "Patch CVE-2024-3888 SQLi on API-Payment-Srv",
                "Unparameterized SQL query in /v2/checkout/authorize endpoint.",
                TriggerSource.VULNERABILITY_CVE, "CVE-2024-3888", "RSK-001", "API-Payment-Srv", "Online Checkout & Payment",
                "DevOps Lead", CapPriority.CRITICAL, CapStage.ASSIGNED_PLANNED,
                LocalDate.of(2026, 12, 4), true, -3, 50, "ISO-A.8.28", "PCI-6.2",
                "", "Reduces RSK-001 from 20 (Critical) -> 6 (Medium)", 97);
        seedMilestones(c14, List.of(
                new MsSeed("Activate WAF virtual patch signature #942100", true),
                new MsSeed("Refactor SQL queries to prepared statements in v4.18.2", true),
                new MsSeed("Pass automated SAST/DAST regression gate", false),
                new MsSeed("Deploy hotfix to CDE production & upload rescan proof", false)));
        seedEvidence(c14, "EVD-002", "WAF_Virtual_Patch_942100.pdf", "PDF", "DevOps Lead");

        RemediationCap c13 = seedCap("CAP-013", "Upgrade Edge-FW-01 FortiOS 7.4.3 (CVE-2024-21762)",
                "Out-of-bounds write RCE in perimeter SSL VPN daemon.",
                TriggerSource.VULNERABILITY_CVE, "CVE-2024-21762", "RSK-004", "Edge-FW-01", "Core Banking API",
                "NetSec Engineering", CapPriority.CRITICAL, CapStage.IN_REMEDIATION,
                LocalDate.of(2026, 12, 5), true, -2, 67, "ISO-A.8.8", "PCI-1.2.1",
                "", "Reduces RSK-004 from 20 (Critical) -> 4 (Low)", 97);
        seedMilestones(c13, List.of(
                new MsSeed("Disable SSL VPN portal on external interface", true),
                new MsSeed("Stage FortiOS 7.4.3 firmware on HA standby node", true),
                new MsSeed("Cut over active node & verify Qualys clean scan", false)));

        RemediationCap c12 = seedCap("CAP-012", "Patch Support-Jump-01 ScreenConnect & Pass ASV Scan",
                "Failed Q4 external ASV scan due to path traversal auth bypass.",
                TriggerSource.COMPLIANCE_GAP, "PCI-Req-11.3", "RSK-006", "Support-Jump-01", "Customer Portal",
                "IT Operations", CapPriority.CRITICAL, CapStage.IN_REMEDIATION,
                LocalDate.of(2026, 12, 3), true, -4, 67, "ISO-A.8.8", "PCI-11.3",
                "", "Restores PCI-DSS v4.0 Req 11.3 passing ASV status", 85);
        seedMilestones(c12, List.of(
                new MsSeed("Isolate Support-Jump-01 from public internet", true),
                new MsSeed("Apply ScreenConnect 23.9.8 security update", true),
                new MsSeed("Complete passing Q4 PCI ASV external rescan", false)));

        RemediationCap c11 = seedCap("CAP-011", "Remediate Vendor SLA & MFA Control Waiver (PayGate)",
                "EXC-001 expires in 7 days; vendor 2026 SOC 2 Type II attestation overdue.",
                TriggerSource.EXPIRING_EXCEPTION, "EXC-001", "RSK-018", "Vendor-Portal-SaaS", "Third-Party Operations",
                "GRC Manager", CapPriority.HIGH, CapStage.ASSIGNED_PLANNED,
                LocalDate.of(2026, 12, 14), false, 7, 33, "ISO-A.5.19", "PCI-12.8",
                "", "Closes EXC-001 & reduces RSK-018 to Low", 68);
        seedMilestones(c11, List.of(
                new MsSeed("Obtain signed PayGate 2026 SOC 2 Type II bridge letter", true),
                new MsSeed("Verify enforced SSO/MFA on Vendor-Portal-SaaS", false),
                new MsSeed("Close EXC-001 waiver in Risk Exceptions register", false)));
        seedEvidence(c11, "EVD-016", "PayGate_SOC2_Bridge_Letter.pdf", "PDF", "GRC Manager");

        RemediationCap c10 = seedCap("CAP-010", "Deploy Enterprise DLP Agent on CDE & Email Gateway",
                "Annex A.8.12 Data Leakage Prevention currently Not Implemented.",
                TriggerSource.COMPLIANCE_GAP, "ISO-A.8.12", "RSK-005", "DB-CardVault", "Core Banking API",
                "SecOps Manager", CapPriority.HIGH, CapStage.ASSIGNED_PLANNED,
                LocalDate.of(2026, 12, 28), false, 21, 33, "ISO-A.8.12", "PCI-3.4",
                "", "Closes ISO-A.8.12 gap & protects PAN exfiltration", 64);
        seedMilestones(c10, List.of(
                new MsSeed("Approve DLP PAN regex policy & exception list", true),
                new MsSeed("Deploy DLP sensor to CDE endpoints & SMTP relay", false),
                new MsSeed("Validate blocked PAN exfiltration test alert", false)));

        RemediationCap c09 = seedCap("CAP-009", "Enforce AES-256 Backup Verification on DB-CardVault",
                "AI Evidence Validator flagged EVD-014 for missing AES-256 cipher header.",
                TriggerSource.EVIDENCE_FAILURE, "EVD-014", "RSK-005", "DB-CardVault", "Core Banking API",
                "DBA / Cloud Sec", CapPriority.CRITICAL, CapStage.IN_REMEDIATION,
                LocalDate.of(2026, 12, 12), false, 5, 67, "ISO-A.8.24", "PCI-Req-3.4",
                "", "Resolves PCI-Req-3.4 AI audit blocker before QSA review", 70);
        seedMilestones(c09, List.of(
                new MsSeed("Enable KMS AES-256-GCM envelope encryption on snapshots", true),
                new MsSeed("Export KMS backup integrity manifest", true),
                new MsSeed("Pass AI Evidence Validator re-check on EVD-014", false)));
        seedEvidence(c09, "EVD-014", "DB_CardVault_Backup_Manifest.json", "JSON", "DBA / Cloud Sec");

        RemediationCap c08 = seedCap("CAP-008", "Forward Legacy Web-Gateway-02 Logs to SIEM over TLS",
                "2 DMZ web gateways not shipping audit logs to SIEM-LogCollector.",
                TriggerSource.RISK_REGISTER, "RSK-012", "RSK-012", "SIEM-LogCollector", "Customer Portal",
                "SOC Lead", CapPriority.HIGH, CapStage.PENDING_VERIFICATION,
                LocalDate.of(2026, 12, 19), false, 12, 100, "ISO-A.8.15", "PCI-10.2",
                "Syslog-TLS forwarding active; 24-hour Splunk ingestion screenshot attached.",
                "Achieves 100% CDE SIEM log ingestion coverage", 62);
        seedMilestones(c08, List.of(
                new MsSeed("Configure rsyslog TLS 1.3 client certificates", true),
                new MsSeed("Verify 24h continuous ingestion in Splunk", true)));
        seedEvidence(c08, "EVD-003", "Splunk_24h_Ingestion_Proof.png", "PNG", "SOC Lead");

        RemediationCap c07 = seedCap("CAP-007", "Harden K8s-Prod-Cluster CIS Benchmark Controls",
                "Missing pod security admission and privileged container restrictions.",
                TriggerSource.RISK_REGISTER, "RSK-011", "RSK-011", "K8s-Prod-Cluster", "Online Checkout & Payment",
                "Platform Eng", CapPriority.MEDIUM, CapStage.IN_REMEDIATION,
                LocalDate.of(2026, 12, 24), false, 17, 50, "ISO-A.8.9", "PCI-2.2",
                "", "Enforces CIS Kubernetes Benchmark Level 1 across prod", 55);
        seedMilestones(c07, List.of(
                new MsSeed("Enable restricted PodSecurity admission controller", true),
                new MsSeed("Run kube-bench CIS Level 1 verification", false)));

        RemediationCap c06 = seedCap("CAP-006", "Execute Customer Portal DR Failover & Refresh EVD-015",
                "Semi-annual DR failover evidence expired 10 days ago.",
                TriggerSource.EVIDENCE_FAILURE, "EVD-015", "RSK-014", "DR-Site-Frankfurt", "Customer Portal",
                "IT Operations", CapPriority.MEDIUM, CapStage.ASSIGNED_PLANNED,
                LocalDate.of(2026, 12, 21), false, 14, 33, "ISO-A.5.29", "PCI-12.10",
                "", "Confirms RTO < 4h & refreshes ISO-A.5.29 evidence", 52);
        seedMilestones(c06, List.of(
                new MsSeed("Approve Frankfurt DR failover runbook", true),
                new MsSeed("Execute live failover drill & capture RTO metrics", false),
                new MsSeed("Upload signed DR test report as EVD-015", false)));
        seedEvidence(c06, "EVD-015", "DR_Failover_Runbook_Q4.pdf", "PDF", "IT Operations");

        RemediationCap c05 = seedCap("CAP-005", "Rotate Legacy ERP Service Account & Enforce PAM Vault",
                "EXC-005 service account password rotation waiver expiring.",
                TriggerSource.EXPIRING_EXCEPTION, "EXC-005", "RSK-007", "Core-AD-DC01", "Identity & IAM",
                "IAM Architect", CapPriority.HIGH, CapStage.PENDING_VERIFICATION,
                LocalDate.of(2026, 12, 16), false, 9, 100, "ISO-A.8.5", "PCI-8.4",
                "CyberArk PAM onboarding complete; source-IP ACL verified.",
                "Mitigates lateral movement risk on Core-AD-DC01", 60);
        seedMilestones(c05, List.of(
                new MsSeed("Onboard ERP service account to CyberArk PAM", true),
                new MsSeed("Apply source-IP Kerberos ACL restriction", true)));
        seedEvidence(c05, "EVD-005", "CyberArk_PAM_Onboarding_Audit.pdf", "PDF", "IAM Architect");

        RemediationCap c04 = seedCap("CAP-004", "Enforce TLS 1.3 on Web-Checkout-GW & Retire TLS 1.1",
                "Legacy TLS 1.1 cipher suite detected on payment gateway load balancer.",
                TriggerSource.COMPLIANCE_GAP, "PCI-Req-4.2", "RSK-003", "Web-Checkout-GW", "Online Checkout & Payment",
                "NetSec Engineering", CapPriority.HIGH, CapStage.PENDING_VERIFICATION,
                LocalDate.of(2026, 12, 11), false, 4, 100, "ISO-A.8.24", "PCI-Req-4.2",
                "TLS 1.1 disabled; Qualys SSL Labs A+ scan report uploaded.",
                "Eliminates weak protocol exposure on CDE ingress", 65);
        seedMilestones(c04, List.of(
                new MsSeed("Disable TLS 1.0/1.1 on checkout ALB listeners", true),
                new MsSeed("Upload Qualys SSL Labs A+ verification report", true)));
        seedEvidence(c04, "EVD-019", "Qualys_SSL_Labs_APlus_Report.pdf", "PDF", "NetSec Engineering");

        RemediationCap c03 = seedCap("CAP-003", "Remediate XZ Utils Supply Chain Backdoor on Auth-SSO",
                "Pinned clean xz-libs 5.4.6 package across SSO identity containers.",
                TriggerSource.VULNERABILITY_CVE, "CVE-2024-3094", "RSK-002", "Auth-SSO-Prod", "Identity & IAM",
                "Linux Infra", CapPriority.CRITICAL, CapStage.VERIFIED_CLOSED,
                LocalDate.of(2026, 11, 20), false, 0, 100, "ISO-A.8.8", "PCI-6.3.3",
                "Verified clean xz-libs 5.4.6 SHA-256 hashes via authenticated rescan.",
                "Eliminated critical supply-chain backdoor exposure", 20);
        c03.setClosedAt(Instant.now());
        caps.save(c03);
        seedEvidence(c03, "EVD-017", "Auth_SSO_SHA256_Rescan.log", "LOG", "Linux Infra");

        RemediationCap c02 = seedCap("CAP-002", "Enforce FIDO2 Hardware MFA on All AWS Prod Root & IAM",
                "Mandatory hardware security keys for all production cloud administrators.",
                TriggerSource.COMPLIANCE_GAP, "PCI-Req-8.4", "RSK-007", "AWS-Prod-VPC", "Cloud Infrastructure",
                "IAM Architect", CapPriority.HIGH, CapStage.VERIFIED_CLOSED,
                LocalDate.of(2026, 11, 25), false, 0, 100, "ISO-A.8.5", "PCI-8.4",
                "AWS IAM Credential Report (EVD-008) verified 100% hardware MFA.",
                "Achieved 100% phishing-resistant MFA on AWS Prod", 18);
        c02.setClosedAt(Instant.now());
        caps.save(c02);
        seedEvidence(c02, "EVD-008", "AWS_IAM_Credential_Report.csv", "CSV", "IAM Architect");

        RemediationCap c01 = seedCap("CAP-001", "Complete Q4 Employee Security & Phishing Training (>95%)",
                "Annual ISO 27001 A.6.3 & PCI-DSS 12.6 workforce awareness sign-off.",
                TriggerSource.COMPLIANCE_GAP, "ISO-A.6.3", "RSK-010", "LMS-Training-Cloud", "Corporate Governance",
                "HR Security", CapPriority.LOW, CapStage.VERIFIED_CLOSED,
                LocalDate.of(2026, 11, 30), false, 0, 100, "ISO-A.6.3", "PCI-12.6",
                "Workday LMS completion export (EVD-011) approved by CISO.",
                "Maintains 98% workforce security awareness compliance", 10);
        c01.setClosedAt(Instant.now());
        caps.save(c01);
        seedEvidence(c01, "EVD-011", "Workday_LMS_Q4_Completion.csv", "CSV", "HR Security");
    }

    private record MsSeed(String title, boolean done) {
    }

    private RemediationCap seedCap(
            String code, String title, String notes, TriggerSource source, String triggerId, String riskCode,
            String asset, String service, String owner, CapPriority priority, CapStage stage,
            LocalDate due, boolean breached, int delta, int progress, String iso, String pci,
            String rescan, String impact, int aiScore) {
        RemediationCap c = new RemediationCap();
        c.setCapCode(code);
        c.setTitle(title);
        c.setRootCauseNotes(notes);
        c.setTriggerSource(source);
        c.setLinkedTriggerId(triggerId);
        c.setLinkedRiskCode(riskCode);
        c.setAffectedAsset(asset);
        c.setBusinessService(service);
        c.setOwner(owner);
        c.setPriority(priority);
        c.setStage(stage);
        c.setDueDate(due);
        c.setSlaBreached(breached);
        c.setSlaDaysDelta(delta);
        c.setProgressPct(progress);
        c.setIsoControls(iso);
        c.setPciRequirements(pci);
        c.setRescanAuditSummary(rescan);
        c.setResidualRiskImpact(impact);
        c.setAiPriorityScore(aiScore);
        return caps.save(c);
    }

    private void seedMilestones(RemediationCap cap, List<MsSeed> list) {
        int order = 1;
        for (MsSeed s : list) {
            RemediationCapMilestone m = new RemediationCapMilestone();
            m.setCap(cap);
            m.setSortOrder(order++);
            m.setTitle(s.title());
            m.setCompleted(s.done());
            if (s.done()) {
                m.setCompletedAt(Instant.now());
            }
            milestones.save(m);
        }
    }

    private void seedEvidence(RemediationCap cap, String code, String name, String type, String by) {
        RemediationCapEvidence e = new RemediationCapEvidence();
        e.setCap(cap);
        e.setEvidenceCode(code);
        e.setArtifactName(name);
        e.setFileType(type);
        e.setUploadedBy(by);
        evidenceRepo.save(e);
    }

    // --- Helpers ---

    private RemediationCap findCap(Long id) {
        return caps.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CAP task not found"));
    }

    private User loadActor(Long actorId) {
        return actorId == null ? null : users.findById(actorId).orElse(null);
    }

    private void recalculateProgress(RemediationCap c) {
        List<RemediationCapMilestone> list = milestones.findByCapIdOrderBySortOrderAscIdAsc(c.getId());
        if (list.isEmpty()) {
            return;
        }
        long done = list.stream().filter(RemediationCapMilestone::isCompleted).count();
        c.setProgressPct((int) Math.round(done * 100.0 / list.size()));
    }

    private List<WatchlistAlert> buildWatchlist(List<RemediationCap> openCaps) {
        List<WatchlistAlert> alerts = new ArrayList<>();
        openCaps.stream()
                .filter(c -> c.getTriggerSource() == TriggerSource.EXPIRING_EXCEPTION)
                .findFirst()
                .ifPresent(c -> alerts.add(new WatchlistAlert(
                        "Exception Expiring", "WARNING", c.getCapCode(),
                        "[Exception Expiring] " + c.getCapCode() + " " + c.getTitle(),
                        "Links: " + c.getLinkedTriggerId() + ", " + c.getIsoControls() + " — Waiver expires in " + Math.max(1, c.getSlaDaysDelta()) + " days")));

        openCaps.stream()
                .filter(RemediationCap::isSlaBreached)
                .findFirst()
                .ifPresent(c -> alerts.add(new WatchlistAlert(
                        "SLA Breached", "CRITICAL", c.getCapCode(),
                        "[SLA Breached] " + c.getCapCode() + " " + c.getTitle(),
                        "Links: " + c.getLinkedRiskCode() + ", " + c.getIsoControls() + ", " + c.getPciRequirements()
                                + " — " + Math.abs(c.getSlaDaysDelta()) + " days past critical SLA")));

        openCaps.stream()
                .filter(c -> c.getTriggerSource() == TriggerSource.EVIDENCE_FAILURE)
                .findFirst()
                .ifPresent(c -> alerts.add(new WatchlistAlert(
                        "AI Evidence Gap", "INFO", c.getCapCode(),
                        "[AI Evidence Gap] " + c.getCapCode() + " " + c.getTitle(),
                        "Links: " + c.getLinkedTriggerId() + ", " + c.getPciRequirements() + " — Cipher header verification required")));
        return alerts;
    }

    private CapSummaryResponse toSummary(RemediationCap c) {
        return new CapSummaryResponse(
                c.getId(),
                c.getCapCode(),
                c.getTitle(),
                c.getRootCauseNotes(),
                c.getTriggerSource(),
                c.getTriggerSource().getLabel(),
                c.getLinkedTriggerId(),
                c.getLinkedRiskCode(),
                c.getAffectedAsset(),
                c.getBusinessService(),
                c.getOwner(),
                c.getPriority(),
                c.getPriority().getLabel(),
                c.getStage(),
                c.getStage().getLabel(),
                c.getDueDate(),
                c.isSlaBreached(),
                formatSlaStatus(c),
                c.isEscalated(),
                c.getProgressPct(),
                splitCsv(c.getIsoControls()),
                splitCsv(c.getPciRequirements()),
                c.getAiPriorityScore());
    }

    private CapDetailResponse toDetail(RemediationCap c) {
        List<MilestoneResponse> ms = milestones.findByCapIdOrderBySortOrderAscIdAsc(c.getId()).stream()
                .map(m -> new MilestoneResponse(m.getId(), m.getSortOrder(), m.getTitle(), m.isCompleted(), m.getCompletedAt()))
                .toList();
        List<EvidenceResponse> evs = evidenceRepo.findByCapIdOrderByUploadedAtDescIdDesc(c.getId()).stream()
                .map(e -> new EvidenceResponse(e.getId(), e.getEvidenceCode(), e.getArtifactName(), e.getFileType(), e.getUploadedBy(), e.getUploadedAt()))
                .toList();

        return new CapDetailResponse(
                c.getId(),
                c.getCapCode(),
                c.getTitle(),
                c.getRootCauseNotes(),
                c.getTriggerSource(),
                c.getTriggerSource().getLabel(),
                c.getLinkedTriggerId(),
                c.getLinkedRiskCode(),
                c.getAffectedAsset(),
                c.getBusinessService(),
                c.getOwner(),
                c.getPriority(),
                c.getPriority().getLabel(),
                c.getStage(),
                c.getStage().getLabel(),
                c.getStage().getStepOrder(),
                c.getDueDate(),
                c.isSlaBreached(),
                formatSlaStatus(c),
                c.isEscalated(),
                c.getEscalatedAt(),
                c.getProgressPct(),
                splitCsv(c.getIsoControls()),
                splitCsv(c.getPciRequirements()),
                c.getRescanAuditSummary(),
                c.getResidualRiskImpact(),
                c.getAiPriorityScore(),
                c.getClosedAt(),
                ms,
                evs);
    }

    private String formatSlaStatus(RemediationCap c) {
        if (c.getStage() == CapStage.VERIFIED_CLOSED) {
            return "Closed";
        }
        if (c.isSlaBreached()) {
            return "Breached (" + Math.max(1, Math.abs(c.getSlaDaysDelta())) + "d)";
        }
        if (c.getSlaDaysDelta() > 0 && c.getSlaDaysDelta() <= 7) {
            return "Due in " + c.getSlaDaysDelta() + "d";
        }
        return c.getDueDate() + " (" + Math.max(0, c.getSlaDaysDelta()) + "d)";
    }

    private int computeAiScore(CapPriority priority, boolean breached) {
        int base = switch (priority) {
            case CRITICAL -> 75;
            case HIGH -> 62;
            case MEDIUM -> 48;
            case LOW -> 30;
        };
        return Math.min(99, breached ? base + 22 : base);
    }

    private String nextCapCode() {
        int max = caps.findAllByOrderByCapCodeDesc().stream()
                .map(RemediationCap::getCapCode)
                .mapToInt(this::extractTrailingInt)
                .max()
                .orElse(0);
        return String.format("CAP-%03d", max + 1);
    }

    private String nextEvidenceCode() {
        int max = evidenceRepo.findAll().stream()
                .map(RemediationCapEvidence::getEvidenceCode)
                .mapToInt(this::extractTrailingInt)
                .max()
                .orElse(20);
        return String.format("EVD-%03d", max + 1);
    }

    private int extractTrailingInt(String code) {
        if (code == null) {
            return 0;
        }
        Matcher m = CODE_NUM_PATTERN.matcher(code);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    private void applyMappedControls(RemediationCap c, String mappedControls) {
        if (mappedControls == null || mappedControls.isBlank()) {
            c.setIsoControls("");
            c.setPciRequirements("");
            return;
        }
        List<String> iso = new ArrayList<>();
        List<String> pci = new ArrayList<>();
        for (String token : mappedControls.split(",")) {
            String t = token.trim();
            if (t.isEmpty()) {
                continue;
            }
            if (t.toUpperCase(Locale.ROOT).startsWith("PCI")) {
                pci.add(t);
            } else {
                iso.add(t);
            }
        }
        c.setIsoControls(String.join(",", iso));
        c.setPciRequirements(String.join(",", pci));
    }

    private boolean matchesFramework(RemediationCap c, String fw) {
        if (fw.isEmpty() || "ALL".equals(fw)) {
            return true;
        }
        if (fw.contains("ISO")) {
            return !splitCsv(c.getIsoControls()).isEmpty();
        }
        if (fw.contains("PCI")) {
            return !splitCsv(c.getPciRequirements()).isEmpty();
        }
        return true;
    }

    private boolean matchesSearch(RemediationCap c, String q) {
        return contains(c.getCapCode(), q)
                || contains(c.getTitle(), q)
                || contains(c.getOwner(), q)
                || contains(c.getAffectedAsset(), q)
                || contains(c.getBusinessService(), q)
                || contains(c.getLinkedTriggerId(), q)
                || contains(c.getIsoControls(), q)
                || contains(c.getPciRequirements(), q);
    }

    private boolean contains(String v, String q) {
        return v != null && v.toLowerCase(Locale.ROOT).contains(q);
    }

    private List<String> splitCsv(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private int pct(long part, long total) {
        if (total <= 0) {
            return 0;
        }
        return (int) Math.round(part * 100.0 / total);
    }

    private String csv(String value) {
        if (value == null) {
            return "";
        }
        String safe = value;
        if (!safe.isEmpty() && ("=+-@\t\r".indexOf(safe.charAt(0)) >= 0)) {
            safe = "'" + safe;
        }
        if (safe.contains(",") || safe.contains("\"") || safe.contains("\n")) {
            return "\"" + safe.replace("\"", "\"\"") + "\"";
        }
        return safe;
    }
}
