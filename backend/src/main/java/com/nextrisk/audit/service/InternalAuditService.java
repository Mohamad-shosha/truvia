package com.nextrisk.audit.service;

import com.nextrisk.activity.ActivityService;
import com.nextrisk.audit.InternalAuditEnums.AuditFramework;
import com.nextrisk.audit.InternalAuditEnums.AuditStage;
import com.nextrisk.audit.InternalAuditEnums.FindingClassification;
import com.nextrisk.audit.InternalAuditEnums.FindingStatus;
import com.nextrisk.audit.InternalAuditEnums.WorkpaperResult;
import com.nextrisk.audit.dto.InternalAuditDtos.AiReadinessScannerResponse;
import com.nextrisk.audit.dto.InternalAuditDtos.AuditDetailResponse;
import com.nextrisk.audit.dto.InternalAuditDtos.AuditOverviewResponse;
import com.nextrisk.audit.dto.InternalAuditDtos.AuditRequest;
import com.nextrisk.audit.dto.InternalAuditDtos.AuditResponse;
import com.nextrisk.audit.dto.InternalAuditDtos.AuditWatchlistAlert;
import com.nextrisk.audit.dto.InternalAuditDtos.FindingCreateRequest;
import com.nextrisk.audit.dto.InternalAuditDtos.FindingResponse;
import com.nextrisk.audit.dto.InternalAuditDtos.FindingUpdateRequest;
import com.nextrisk.audit.dto.InternalAuditDtos.ReadinessBlockerDto;
import com.nextrisk.audit.dto.InternalAuditDtos.StageCountItem;
import com.nextrisk.audit.dto.InternalAuditDtos.TraceabilityTabResponse;
import com.nextrisk.audit.dto.InternalAuditDtos.WorkpaperCreateRequest;
import com.nextrisk.audit.dto.InternalAuditDtos.WorkpaperResponse;
import com.nextrisk.audit.dto.InternalAuditDtos.WorkpaperResultRequest;
import com.nextrisk.audit.dto.InternalAuditDtos.WorkpaperTestOutcomeResponse;
import com.nextrisk.audit.entity.AuditFinding;
import com.nextrisk.audit.entity.AuditWorkpaper;
import com.nextrisk.audit.entity.InternalAudit;
import com.nextrisk.audit.repository.AuditFindingRepository;
import com.nextrisk.audit.repository.AuditWorkpaperRepository;
import com.nextrisk.audit.repository.InternalAuditRepository;
import com.nextrisk.auth.entity.User;
import com.nextrisk.auth.repository.UserRepository;
import com.nextrisk.auth.service.AuthService;
import com.nextrisk.common.ApiException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InternalAuditService {

    private final InternalAuditRepository audits;
    private final AuditFindingRepository findings;
    private final AuditWorkpaperRepository workpapers;
    private final UserRepository users;
    private final ActivityService activity;

    public InternalAuditService(
            InternalAuditRepository audits,
            AuditFindingRepository findings,
            AuditWorkpaperRepository workpapers,
            UserRepository users,
            ActivityService activity) {
        this.audits = audits;
        this.findings = findings;
        this.workpapers = workpapers;
        this.users = users;
        this.activity = activity;
    }

    // ─── Overview & AI Audit Readiness Scanner ─────────────────────────────────────

    @Transactional(readOnly = true)
    public AuditOverviewResponse overview() {
        List<InternalAudit> allAudits = audits.findAllByOrderByTargetDateAscIdAsc();
        List<AuditFinding> allFindings = findings.findAllByOrderByIdAsc();
        List<AuditWorkpaper> allWp = workpapers.findAllByOrderByIdAsc();

        long activePlanned = allAudits.stream().filter(a -> a.getStage() != AuditStage.CLOSED).count();
        long fieldwork = allAudits.stream().filter(a -> a.getStage() == AuditStage.FIELDWORK).count();

        List<AuditFinding> openFindings = allFindings.stream()
                .filter(f -> f.getStatus() != FindingStatus.CLOSED).toList();
        long majorOpen = openFindings.stream().filter(f -> f.getClassification() == FindingClassification.MAJOR_NCR).count();
        long minorOpen = openFindings.stream().filter(f -> f.getClassification() == FindingClassification.MINOR_NCR).count();
        long ofiOpen = openFindings.stream().filter(f -> f.getClassification() == FindingClassification.OFI).count();
        long closedFindings = allFindings.size() - openFindings.size();

        long tested = allWp.stream().filter(w -> w.getTestResult() != WorkpaperResult.NOT_TESTED).count();
        long passed = allWp.stream().filter(w -> w.getTestResult() == WorkpaperResult.PASS).count();
        int passRate = pct(passed, tested);

        long linkedCap = allFindings.stream()
                .filter(f -> f.getLinkedCapCode() != null && !f.getLinkedCapCode().isBlank()).count();
        long pendingVer = allFindings.stream()
                .filter(f -> f.getStatus() == FindingStatus.PENDING_VERIFICATION).count();

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        long nextCertDays = allAudits.stream()
                .filter(a -> a.getStage() != AuditStage.CLOSED && !a.getTargetDate().isBefore(today))
                .mapToLong(a -> ChronoUnit.DAYS.between(today, a.getTargetDate()))
                .min()
                .orElse(42L);

        int isoCov = averageProgress(allAudits, AuditFramework.ISO_27001_2022);
        int pciCov = averageProgress(allAudits, AuditFramework.PCI_DSS_V4);
        int readiness = allAudits.isEmpty() ? 0
                : (int) Math.round(allAudits.stream().mapToInt(InternalAudit::getProgressPct).average().orElse(0));

        List<StageCountItem> pipeline = new ArrayList<>();
        for (AuditStage st : AuditStage.values()) {
            long c = allAudits.stream().filter(a -> a.getStage() == st).count();
            pipeline.add(new StageCountItem(st, st.label(), c, pct(c, allAudits.size())));
        }

        List<AuditWatchlistAlert> alerts = new ArrayList<>();
        for (AuditFinding f : openFindings.stream().limit(4).toList()) {
            String sev = f.getClassification() == FindingClassification.MAJOR_NCR ? "CRITICAL"
                    : (f.getClassification() == FindingClassification.MINOR_NCR ? "MEDIUM" : "INFO");
            alerts.add(new AuditWatchlistAlert(
                    f.getId(), f.getFindingCode(), sev,
                    "[" + f.getClassification().label() + "] " + f.getFindingCode() + " (" + f.getControlRef() + ")",
                    f.getTitle()));
        }

        return new AuditOverviewResponse(
                activePlanned, fieldwork, openFindings.size(), majorOpen, minorOpen, ofiOpen, closedFindings,
                readiness, tested, allWp.size(), passRate, linkedCap, pendingVer, nextCertDays,
                isoCov, pciCov, pipeline, alerts);
    }

    @Transactional(readOnly = true)
    public AiReadinessScannerResponse aiReadinessScanner() {
        AuditOverviewResponse ov = overview();
        List<ReadinessBlockerDto> blockers = findings.findAllByOrderByIdAsc().stream()
                .filter(f -> f.getStatus() != FindingStatus.CLOSED)
                .limit(6)
                .map(f -> {
                    String ref = f.getLinkedEvidenceCode() != null ? f.getLinkedEvidenceCode()
                            : (f.getLinkedCapCode() != null ? f.getLinkedCapCode() : f.getControlRef());
                    return new ReadinessBlockerDto(
                            f.getId(), f.getFindingCode(), ref,
                            f.getTitle() + " (" + f.getControlRef() + ").");
                })
                .toList();
        return new AiReadinessScannerResponse(
                ov.auditReadinessScore(),
                ov.nextCertificationDays(),
                "ISO 27001 Stage 2 Surveillance",
                blockers);
    }

    // ─── Tab 1: Audit Plan & Schedule ──────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<AuditResponse> listAudits(String q, AuditStage stage, AuditFramework framework) {
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        Map<Long, List<AuditFinding>> byAudit = findingsByAudit();
        return audits.findAllByOrderByTargetDateAscIdAsc().stream()
                .filter(a -> stage == null || a.getStage() == stage)
                .filter(a -> framework == null || a.getFramework() == framework)
                .filter(a -> needle.isEmpty() || contains(a.getAuditCode(), needle)
                        || contains(a.getTitle(), needle) || contains(a.getLeadAuditor(), needle)
                        || contains(a.getScope(), needle))
                .map(a -> toAuditResponse(a, byAudit.getOrDefault(a.getId(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    public AuditDetailResponse getAuditDetail(long id) {
        InternalAudit a = findAudit(id);
        List<AuditFinding> list = findings.findByAuditIdOrderByIdAsc(id);
        List<FindingResponse> fDtos = list.stream().map(f -> toFindingResponse(f, a.getAuditCode())).toList();
        return new AuditDetailResponse(toAuditResponse(a, list), fDtos);
    }

    @Transactional
    public AuditResponse createAudit(String actorSubject, AuditRequest req) {
        User actor = findActor(actorSubject);
        Instant now = Instant.now();
        InternalAudit a = new InternalAudit();
        applyAudit(a, req);
        a.setCreatedAt(now);
        a.setUpdatedAt(now);
        InternalAudit saved = audits.saveAndFlush(a);
        saved.setAuditCode(String.format("AUD-%d-%02d", saved.getTargetDate().getYear(), saved.getId()));
        saved = audits.save(saved);
        activity.record(actor, ActivityService.INTERNAL_AUDIT_UPDATED,
                "Scheduled internal audit " + saved.getAuditCode(), saved.getTitle());
        return toAuditResponse(saved, List.of());
    }

    @Transactional
    public AuditResponse updateAudit(String actorSubject, long id, AuditRequest req) {
        InternalAudit a = findAudit(id);
        User actor = findActor(actorSubject);
        applyAudit(a, req);
        a.setUpdatedAt(Instant.now());
        InternalAudit saved = audits.save(a);
        activity.record(actor, ActivityService.INTERNAL_AUDIT_UPDATED,
                "Updated " + saved.getAuditCode() + " stage to \"" + saved.getStage().label() + "\"",
                saved.getTitle());
        return toAuditResponse(saved, findings.findByAuditIdOrderByIdAsc(id));
    }

    @Transactional
    public AuditResponse advanceAuditStage(String actorSubject, long id) {
        InternalAudit a = findAudit(id);
        User actor = findActor(actorSubject);
        AuditStage next = a.getStage().next();
        a.setStage(next);
        a.setProgressPct(Math.max(a.getProgressPct(), next.defaultProgress()));
        a.setUpdatedAt(Instant.now());
        InternalAudit saved = audits.save(a);
        activity.record(actor, ActivityService.INTERNAL_AUDIT_UPDATED,
                "Advanced " + saved.getAuditCode() + " to " + next.label() + " (" + saved.getProgressPct() + "%)",
                saved.getTitle());
        return toAuditResponse(saved, findings.findByAuditIdOrderByIdAsc(id));
    }

    @Transactional
    public void deleteAudit(long id) {
        audits.delete(findAudit(id));
    }

    @Transactional(readOnly = true)
    public String exportAuditBriefMarkdown(long id) {
        InternalAudit a = findAudit(id);
        List<AuditFinding> list = findings.findByAuditIdOrderByIdAsc(id);
        StringBuilder sb = new StringBuilder();
        sb.append("# Internal Audit Brief: ").append(a.getAuditCode()).append(" — ").append(a.getTitle()).append("\n\n");
        sb.append("- **Framework:** ").append(a.getFramework().label()).append('\n');
        sb.append("- **Lead Auditor:** ").append(a.getLeadAuditor()).append('\n');
        sb.append("- **Stage:** ").append(a.getStage().label()).append(" (").append(a.getProgressPct()).append("%)\n");
        sb.append("- **Target Date:** ").append(a.getTargetDate()).append('\n');
        sb.append("- **Scope:** ").append(a.getScope()).append("\n\n");
        sb.append("## Findings & Non-Conformities (").append(list.size()).append(")\n");
        for (AuditFinding f : list) {
            sb.append("- **").append(f.getFindingCode()).append("** [").append(f.getClassification().label())
                    .append(" · ").append(f.getStatus().label()).append("]: ").append(f.getTitle())
                    .append(" (Control: ").append(f.getControlRef()).append(")\n");
        }
        return sb.toString();
    }

    // ─── Tab 2: Findings & Non-Conformities (NCR) Register ─────────────────────────

    @Transactional(readOnly = true)
    public List<FindingResponse> listFindings(String q, FindingClassification classification, FindingStatus status, Long auditId) {
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        Map<Long, String> auditCodes = auditCodeMap();
        return findings.findAllByOrderByIdAsc().stream()
                .filter(f -> auditId == null || f.getAuditId().equals(auditId))
                .filter(f -> classification == null || f.getClassification() == classification)
                .filter(f -> status == null || f.getStatus() == status)
                .filter(f -> needle.isEmpty() || contains(f.getFindingCode(), needle) || contains(f.getTitle(), needle)
                        || contains(f.getControlRef(), needle) || contains(f.getTargetAssetOrPolicy(), needle)
                        || contains(auditCodes.get(f.getAuditId()), needle))
                .map(f -> toFindingResponse(f, auditCodes.get(f.getAuditId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public FindingResponse getFinding(long id) {
        AuditFinding f = findFinding(id);
        return toFindingResponse(f, findAudit(f.getAuditId()).getAuditCode());
    }

    @Transactional
    public FindingResponse createFinding(String actorSubject, FindingCreateRequest req) {
        InternalAudit audit = findAudit(req.auditId());
        User actor = findActor(actorSubject);
        Instant now = Instant.now();
        AuditFinding f = new AuditFinding();
        f.setAuditId(audit.getId());
        f.setTitle(req.title().trim());
        f.setClassification(req.classification());
        f.setControlRef(req.controlRef().trim());
        f.setTargetAssetOrPolicy(trimOrNull(req.targetAssetOrPolicy()));
        f.setLinkedRiskCode(trimOrNull(req.linkedRiskCode()));
        f.setLinkedCapCode(trimOrNull(req.linkedCapCode()));
        f.setLinkedEvidenceCode(trimOrNull(req.linkedEvidenceCode()));
        f.setStatus(f.getLinkedCapCode() != null ? FindingStatus.CAP_IN_PROGRESS : FindingStatus.OPEN);
        f.setRootCause(trimOrNull(req.rootCause()));
        f.setAuditorNotes(trimOrNull(req.auditorNotes()));
        f.setCreatedAt(now);
        f.setUpdatedAt(now);
        AuditFinding saved = findings.saveAndFlush(f);
        saved.setFindingCode(String.format("FND-%03d", saved.getId()));
        saved = findings.save(saved);
        activity.record(actor, ActivityService.AUDIT_FINDING_UPDATED,
                "Logged " + saved.getClassification().label() + " " + saved.getFindingCode(),
                saved.getTitle() + " (" + audit.getAuditCode() + ")");
        return toFindingResponse(saved, audit.getAuditCode());
    }

    @Transactional
    public FindingResponse updateFinding(String actorSubject, long id, FindingUpdateRequest req) {
        AuditFinding f = findFinding(id);
        User actor = findActor(actorSubject);
        if (req.status() != null) {
            f.setStatus(req.status());
            f.setClosedAt(req.status() == FindingStatus.CLOSED ? Instant.now() : null);
        }
        if (req.rootCause() != null) f.setRootCause(trimOrNull(req.rootCause()));
        if (req.auditorNotes() != null) f.setAuditorNotes(trimOrNull(req.auditorNotes()));
        f.setUpdatedAt(Instant.now());
        AuditFinding saved = findings.save(f);
        activity.record(actor, ActivityService.AUDIT_FINDING_UPDATED,
                "Updated finding " + saved.getFindingCode() + " (" + saved.getStatus().label() + ")",
                saved.getTitle());
        return toFindingResponse(saved, findAudit(saved.getAuditId()).getAuditCode());
    }

    @Transactional
    public FindingResponse openCapForFinding(String actorSubject, long id) {
        AuditFinding f = findFinding(id);
        User actor = findActor(actorSubject);
        String cap = (f.getLinkedCapCode() != null && !f.getLinkedCapCode().isBlank())
                ? f.getLinkedCapCode()
                : String.format("CAP-%03d", f.getId());
        f.setLinkedCapCode(cap);
        if (f.getStatus() == FindingStatus.OPEN) {
            f.setStatus(FindingStatus.CAP_IN_PROGRESS);
        }
        f.setUpdatedAt(Instant.now());
        AuditFinding saved = findings.save(f);
        activity.record(actor, ActivityService.AUDIT_FINDING_UPDATED,
                "Opened " + cap + " for " + saved.getFindingCode(), saved.getTitle());
        return toFindingResponse(saved, findAudit(saved.getAuditId()).getAuditCode());
    }

    @Transactional
    public FindingResponse verifyAndCloseFinding(String actorSubject, long id) {
        AuditFinding f = findFinding(id);
        User actor = findActor(actorSubject);
        Instant now = Instant.now();
        f.setStatus(FindingStatus.CLOSED);
        f.setClosedAt(now);
        f.setUpdatedAt(now);
        AuditFinding saved = findings.save(f);
        activity.record(actor, ActivityService.AUDIT_FINDING_UPDATED,
                "Verified evidence & closed NCR " + saved.getFindingCode(), saved.getTitle());
        return toFindingResponse(saved, findAudit(saved.getAuditId()).getAuditCode());
    }

    @Transactional(readOnly = true)
    public String exportFindingBriefMarkdown(long id) {
        AuditFinding f = findFinding(id);
        String auditCode = findAudit(f.getAuditId()).getAuditCode();
        return "# NCR Brief: " + f.getFindingCode() + " — " + f.getTitle() + "\n\n"
                + "- **Audit:** " + auditCode + "\n"
                + "- **Classification:** " + f.getClassification().label() + "\n"
                + "- **Control:** " + f.getControlRef() + "\n"
                + "- **Status:** " + f.getStatus().label() + "\n"
                + "- **Target Asset / Policy:** " + (f.getTargetAssetOrPolicy() == null ? "—" : f.getTargetAssetOrPolicy()) + "\n"
                + "- **Linked Risk / CAP / Evidence:** "
                + safe(f.getLinkedRiskCode()) + " / " + safe(f.getLinkedCapCode()) + " / " + safe(f.getLinkedEvidenceCode()) + "\n\n"
                + "## Root Cause Analysis\n" + (f.getRootCause() == null ? "Pending analysis." : f.getRootCause()) + "\n\n"
                + "## Auditor Notes & Management Response\n" + (f.getAuditorNotes() == null ? "None." : f.getAuditorNotes()) + "\n";
    }

    // ─── Tab 3: Control Testing & Fieldwork Workpapers ─────────────────────────────

    @Transactional(readOnly = true)
    public List<WorkpaperResponse> listWorkpapers(Long auditId) {
        Map<Long, String> auditCodes = auditCodeMap();
        List<AuditWorkpaper> list = auditId == null
                ? workpapers.findAllByOrderByIdAsc()
                : workpapers.findByAuditIdOrderByIdAsc(auditId);
        return list.stream().map(w -> toWorkpaperResponse(w, auditCodes.get(w.getAuditId()))).toList();
    }

    @Transactional
    public WorkpaperResponse createWorkpaper(WorkpaperCreateRequest req) {
        InternalAudit audit = findAudit(req.auditId());
        AuditWorkpaper w = new AuditWorkpaper();
        w.setAuditId(audit.getId());
        w.setControlCode(req.controlCode().trim());
        w.setControlTitle(req.controlTitle().trim());
        w.setEvidenceCode(trimOrNull(req.evidenceCode()));
        w.setSamplingMethod(req.samplingMethod().trim());
        w.setTestResult(WorkpaperResult.NOT_TESTED);
        w.setCreatedAt(Instant.now());
        return toWorkpaperResponse(workpapers.save(w), audit.getAuditCode());
    }

    @Transactional
    public WorkpaperTestOutcomeResponse recordWorkpaperResult(String actorSubject, long id, WorkpaperResultRequest req) {
        AuditWorkpaper w = workpapers.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Audit workpaper not found"));
        InternalAudit audit = findAudit(w.getAuditId());
        User actor = findActor(actorSubject);
        w.setTestResult(req.result());
        w.setTestedBy(actor != null ? actor.getFullName() : actorSubject);
        w.setTestedAt(Instant.now());
        AuditWorkpaper saved = workpapers.save(w);

        FindingResponse autoFinding = null;
        if (req.result() == WorkpaperResult.FAIL) {
            autoFinding = createFinding(actorSubject, new FindingCreateRequest(
                    audit.getId(),
                    "Control test failed: " + saved.getControlTitle(),
                    FindingClassification.MAJOR_NCR,
                    saved.getControlCode(),
                    req.targetAssetOrPolicy(),
                    null, null, saved.getEvidenceCode(),
                    "Control failed live fieldwork sampling (" + saved.getSamplingMethod() + ").",
                    "Auto-logged from fieldwork workpaper."));
        } else {
            activity.record(actor, ActivityService.INTERNAL_AUDIT_UPDATED,
                    "Recorded " + req.result().label() + " for " + saved.getControlCode(),
                    audit.getAuditCode() + " · " + saved.getControlTitle());
        }
        return new WorkpaperTestOutcomeResponse(toWorkpaperResponse(saved, audit.getAuditCode()), autoFinding);
    }

    // ─── Tab 4: Traceability Matrix & Governance Log + CSV Export ──────────────────

    @Transactional(readOnly = true)
    public TraceabilityTabResponse traceability() {
        return new TraceabilityTabResponse(listFindings(null, null, null, null), activity.recent(15));
    }

    @Transactional(readOnly = true)
    public String exportCsv() {
        Map<Long, String> auditCodes = auditCodeMap();
        StringBuilder sb = new StringBuilder();
        sb.append("Finding ID,Audit ID,Classification,Control,Title,Target Asset/Policy,Linked Risk,CAP ID,Evidence,Status\n");
        for (AuditFinding f : findings.findAllByOrderByIdAsc()) {
            sb.append(csv(f.getFindingCode())).append(',')
                    .append(csv(auditCodes.get(f.getAuditId()))).append(',')
                    .append(csv(f.getClassification().label())).append(',')
                    .append(csv(f.getControlRef())).append(',')
                    .append(csv(f.getTitle())).append(',')
                    .append(csv(f.getTargetAssetOrPolicy())).append(',')
                    .append(csv(f.getLinkedRiskCode())).append(',')
                    .append(csv(f.getLinkedCapCode())).append(',')
                    .append(csv(f.getLinkedEvidenceCode())).append(',')
                    .append(csv(f.getStatus().label())).append('\n');
        }
        return sb.toString();
    }

    // ─── Helpers ───────────────────────────────────────────────────────────────────

    private void applyAudit(InternalAudit a, AuditRequest req) {
        a.setTitle(req.title().trim());
        a.setFramework(req.framework());
        a.setScope(req.scope().trim());
        a.setLeadAuditor(req.leadAuditor().trim());
        AuditStage st = req.stage() != null ? req.stage() : AuditStage.PLANNED;
        a.setStage(st);
        a.setProgressPct(req.progressPct() != null ? req.progressPct() : st.defaultProgress());
        a.setTargetDate(req.targetDate());
    }

    private InternalAudit findAudit(long id) {
        return audits.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Internal audit not found"));
    }

    private AuditFinding findFinding(long id) {
        return findings.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Audit finding not found"));
    }

    private Map<Long, List<AuditFinding>> findingsByAudit() {
        Map<Long, List<AuditFinding>> map = new HashMap<>();
        for (AuditFinding f : findings.findAllByOrderByIdAsc()) {
            map.computeIfAbsent(f.getAuditId(), k -> new ArrayList<>()).add(f);
        }
        return map;
    }

    private Map<Long, String> auditCodeMap() {
        Map<Long, String> map = new HashMap<>();
        for (InternalAudit a : audits.findAll()) {
            map.put(a.getId(), a.getAuditCode());
        }
        return map;
    }

    private static int averageProgress(List<InternalAudit> list, AuditFramework fw) {
        List<InternalAudit> sub = list.stream()
                .filter(a -> a.getFramework() == fw || a.getFramework() == AuditFramework.INTEGRATED).toList();
        return sub.isEmpty() ? 0 : (int) Math.round(sub.stream().mapToInt(InternalAudit::getProgressPct).average().orElse(0));
    }

    private User findActor(String subject) {
        if (subject == null || subject.isBlank()) return null;
        try {
            return users.findById(AuthService.userIdFrom(subject)).orElse(null);
        } catch (RuntimeException ex) {
            return users.findByEmail(subject).orElse(null);
        }
    }

    private static int pct(long part, long total) { return total == 0 ? 0 : (int) Math.round(part * 100.0 / total); }
    private static boolean contains(String v, String n) { return v != null && v.toLowerCase(Locale.ROOT).contains(n); }
    private static String trimOrNull(String v) { return (v == null || v.trim().isEmpty()) ? null : v.trim(); }
    private static String safe(String v) { return v == null ? "—" : v; }
    private static String csv(String value) {
        if (value == null) return "";
        String s = value;
        if (!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    private AuditResponse toAuditResponse(InternalAudit a, List<AuditFinding> fList) {
        long maj = fList.stream().filter(f -> f.getClassification() == FindingClassification.MAJOR_NCR).count();
        long min = fList.stream().filter(f -> f.getClassification() == FindingClassification.MINOR_NCR).count();
        long ofi = fList.stream().filter(f -> f.getClassification() == FindingClassification.OFI).count();
        return new AuditResponse(
                a.getId(), a.getAuditCode(), a.getTitle(), a.getFramework(), a.getFramework().label(),
                a.getScope(), a.getLeadAuditor(), a.getStage(), a.getStage().label(),
                a.getProgressPct(), a.getTargetDate(), maj, min, ofi, a.getUpdatedAt());
    }

    private FindingResponse toFindingResponse(AuditFinding f, String auditCode) {
        return new FindingResponse(
                f.getId(), f.getFindingCode(), f.getAuditId(), auditCode, f.getTitle(),
                f.getClassification(), f.getClassification().label(), f.getControlRef(),
                f.getTargetAssetOrPolicy(), f.getLinkedRiskCode(), f.getLinkedCapCode(), f.getLinkedEvidenceCode(),
                f.getStatus(), f.getStatus().label(), f.getRootCause(), f.getAuditorNotes(),
                f.getClosedAt(), f.getUpdatedAt());
    }

    private WorkpaperResponse toWorkpaperResponse(AuditWorkpaper w, String auditCode) {
        return new WorkpaperResponse(
                w.getId(), w.getAuditId(), auditCode, w.getControlCode(), w.getControlTitle(),
                w.getEvidenceCode(), w.getSamplingMethod(), w.getTestResult(), w.getTestResult().label(),
                w.getTestedBy(), w.getTestedAt());
    }
}
