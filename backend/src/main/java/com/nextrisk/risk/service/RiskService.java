package com.nextrisk.risk.service;

import com.nextrisk.account.Notification;
import com.nextrisk.account.NotificationService;
import com.nextrisk.activity.ActivityService;
import com.nextrisk.auth.entity.User;
import com.nextrisk.auth.repository.UserRepository;
import com.nextrisk.auth.service.AuthService;
import com.nextrisk.common.ApiException;
import com.nextrisk.risk.RiskEnums.Level;
import com.nextrisk.risk.RiskEnums.Status;
import com.nextrisk.risk.RiskEnums.Treatment;
import com.nextrisk.risk.dto.RiskDtos.AiCorrelationResponse;
import com.nextrisk.risk.dto.RiskDtos.ApplyGuidanceResponse;
import com.nextrisk.risk.dto.RiskDtos.AssignRiskRequest;
import com.nextrisk.risk.dto.RiskDtos.AttackPathItem;
import com.nextrisk.risk.dto.RiskDtos.AttackVectorNode;
import com.nextrisk.risk.dto.RiskDtos.RiskCommentRequest;
import com.nextrisk.risk.dto.RiskDtos.RiskCommentResponse;
import com.nextrisk.risk.dto.RiskDtos.RiskDetailResponse;
import com.nextrisk.risk.dto.RiskDtos.RiskOverview;
import com.nextrisk.risk.dto.RiskDtos.RiskRegisterKpis;
import com.nextrisk.risk.dto.RiskDtos.RiskRegisterPageResponse;
import com.nextrisk.risk.dto.RiskDtos.RiskRequest;
import com.nextrisk.risk.dto.RiskDtos.RiskResponse;
import com.nextrisk.risk.dto.RiskDtos.TrendPoint;
import com.nextrisk.risk.entity.Risk;
import com.nextrisk.risk.entity.RiskComment;
import com.nextrisk.risk.entity.RiskSnapshot;
import com.nextrisk.risk.repository.RiskCommentRepository;
import com.nextrisk.risk.repository.RiskRepository;
import com.nextrisk.risk.repository.RiskSnapshotRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RiskService {

    /** Allowed look-back windows for the dashboard. */
    public static final List<Integer> PERIODS = List.of(7, 30, 90);

    private static final Comparator<Risk> BY_SEVERITY = Comparator
            .comparingInt(Risk::residualScore).reversed()
            .thenComparing(Comparator.comparingInt(Risk::inherentScore).reversed())
            .thenComparing(Risk::getId);

    private final RiskRepository risks;
    private final RiskCommentRepository comments;
    private final RiskSnapshotRepository snapshots;
    private final RiskSnapshotService snapshotService;
    private final UserRepository users;
    private final ActivityService activity;
    private final NotificationService notifications;

    public RiskService(RiskRepository risks, RiskCommentRepository comments, RiskSnapshotRepository snapshots,
            RiskSnapshotService snapshotService, UserRepository users, ActivityService activity,
            NotificationService notifications) {
        this.risks = risks;
        this.comments = comments;
        this.snapshots = snapshots;
        this.snapshotService = snapshotService;
        this.users = users;
        this.activity = activity;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public List<RiskResponse> list() {
        return risks.findAllByOrderByIdAsc().stream().map(RiskResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public RiskRegisterPageResponse registerPage(String q, Level inherentLevel, Status status, Treatment treatment,
            int page, int size) {
        List<Risk> all = risks.findAllByOrderByIdAsc();
        Instant weekAgo = Instant.now().minus(7, ChronoUnit.DAYS);
        long total = all.size();
        long addedThisWeek = all.stream().filter(r -> r.getCreatedAt() != null && r.getCreatedAt().isAfter(weekAgo)).count();
        long critHigh = all.stream().filter(r -> r.isActive() && r.inherentLevel().atLeastHigh()).count();
        long inRem = all.stream().filter(r -> r.getStatus() == Status.IN_PROGRESS).count();
        long closed = all.stream().filter(r -> r.getStatus() == Status.CLOSED).count();

        RiskRegisterKpis kpis = new RiskRegisterKpis(
                total, addedThisWeek,
                critHigh, pct1(critHigh, total),
                inRem, pct1(inRem, total),
                closed, pct1(closed, total));

        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        List<Risk> filtered = all.stream()
                .filter(r -> inherentLevel == null || r.inherentLevel() == inherentLevel)
                .filter(r -> status == null || r.getStatus() == status)
                .filter(r -> treatment == null || r.getTreatment() == treatment)
                .filter(r -> needle.isEmpty() || matchesSearch(r, needle))
                .toList();

        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        int totalFiltered = filtered.size();
        int from = Math.min(safePage * safeSize, totalFiltered);
        int to = Math.min(from + safeSize, totalFiltered);
        List<RiskResponse> content = filtered.subList(from, to).stream().map(RiskResponse::from).toList();
        int totalPages = totalFiltered == 0 ? 0 : (int) Math.ceil((double) totalFiltered / safeSize);

        return new RiskRegisterPageResponse(kpis, content, safePage, safeSize, totalFiltered, totalPages);
    }

    @Transactional(readOnly = true)
    public RiskResponse get(long id) {
        return RiskResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public RiskDetailResponse getDetail(long id) {
        Risk risk = find(id);
        List<RiskCommentResponse> commentList = comments.findByRiskIdOrderByCreatedAtDescIdDesc(id).stream()
                .map(RiskCommentResponse::from).toList();
        return new RiskDetailResponse(RiskResponse.from(risk), buildAiRecommendations(risk), commentList);
    }

    @Transactional
    public RiskResponse resolve(String actorSubject, long id) {
        User actor = actor(actorSubject);
        Risk risk = find(id);
        Instant now = Instant.now();
        risk.changeStatus(Status.CLOSED, now);
        risk.setUpdatedAt(now);
        activity.record(actor, ActivityService.RISK_STATUS, risk.getCode() + " marked as Resolved", risk.getTitle());
        snapshotService.recordToday();
        return RiskResponse.from(risk);
    }

    @Transactional
    public RiskResponse assign(String actorSubject, long id, AssignRiskRequest req) {
        User actor = actor(actorSubject);
        Risk risk = find(id);
        risk.setOwner(req.owner().trim());
        if (req.actionOwner() != null && !req.actionOwner().isBlank()) {
            risk.setActionOwner(req.actionOwner().trim());
        }
        risk.setUpdatedAt(Instant.now());
        activity.record(actor, ActivityService.RISK_UPDATED, risk.getCode() + " assigned to " + risk.getOwner(),
                risk.getTitle());
        return RiskResponse.from(risk);
    }

    @Transactional(readOnly = true)
    public List<RiskCommentResponse> listComments(long riskId) {
        find(riskId);
        return comments.findByRiskIdOrderByCreatedAtDescIdDesc(riskId).stream()
                .map(RiskCommentResponse::from).toList();
    }

    @Transactional
    public RiskCommentResponse addComment(String actorSubject, long riskId, RiskCommentRequest req) {
        User actor = actor(actorSubject);
        Risk risk = find(riskId);
        RiskComment c = new RiskComment();
        c.setRiskId(risk.getId());
        c.setAuthorId(actor.getId());
        c.setAuthorName(actor.getFullName());
        c.setBody(req.body().trim());
        c.setCreatedAt(Instant.now());
        RiskComment saved = comments.save(c);
        activity.record(actor, ActivityService.RISK_UPDATED, "Comment added on " + risk.getCode(),
                saved.getBody().length() > 120 ? saved.getBody().substring(0, 120) + "..." : saved.getBody());
        return RiskCommentResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public AiCorrelationResponse aiCorrelation() {
        List<Risk> highRisks = risks.findAllByOrderByIdAsc().stream()
                .filter(r -> r.isActive() && r.inherentLevel().atLeastHigh())
                .sorted(BY_SEVERITY)
                .limit(5)
                .toList();
        List<AttackPathItem> paths = highRisks.stream().map(r -> {
            String asset = r.getAffectedAsset() != null && !r.getAffectedAsset().isBlank()
                    ? r.getAffectedAsset()
                    : r.getBusinessService();
            String fix = r.getMitigationSummary() != null && !r.getMitigationSummary().isBlank()
                    ? r.getMitigationSummary()
                    : "Enforce least-privilege controls, validate inputs, and schedule remediation verification for " + asset + ".";
            String entryLabel = (r.getThreatSource() != null && !r.getThreatSource().isBlank())
                    ? r.getThreatSource()
                    : "Standard Endpoint";
            String pivotLabel = r.getCategory() != null && !r.getCategory().isBlank()
                    ? r.getCategory()
                    : r.getTitle();
            List<AttackVectorNode> nodes = List.of(
                    new AttackVectorNode(1, "VECTOR 1", entryLabel, "ENTRY"),
                    new AttackVectorNode(2, "VECTOR 2 (" + r.getCode() + ")", pivotLabel, "PIVOT"),
                    new AttackVectorNode(3, "VECTOR 3 TARGET", asset, "TARGET"));
            List<String> steps = buildAiRemediationSteps(r, asset);
            String playbookTitle = "Hardening playbook for " + r.getCode() + " -> " + asset;
            return new AttackPathItem(
                    r.getId(), r.getCode(), r.getTitle(), asset,
                    r.getCode() + " (" + r.inherentLevel() + ") exposes " + asset + " via " + r.getCategory(),
                    fix,
                    playbookTitle,
                    nodes,
                    steps);
        }).toList();
        String headline = paths.isEmpty()
                ? "AI Truvia detected 0 active high-priority lateral movement vectors."
                : "AI Truvia identified " + paths.size() + " lateral movement vector(s) linking "
                        + paths.get(0).riskCode() + " to " + paths.get(0).affectedAsset() + ".";
        return new AiCorrelationResponse(paths.size(), headline, paths);
    }

    @Transactional
    public ApplyGuidanceResponse applyAiGuidance(String actorSubject, long riskId) {
        User actor = actor(actorSubject);
        Risk risk = find(riskId);
        String asset = risk.getAffectedAsset() != null && !risk.getAffectedAsset().isBlank()
                ? risk.getAffectedAsset()
                : risk.getBusinessService();
        List<String> steps = buildAiRemediationSteps(risk, asset);
        Instant now = Instant.now();

        String playbookBlock = "AI Hardening Playbook: " + String.join(" | ", steps);
        String existing = risk.getMitigationSummary() == null ? "" : risk.getMitigationSummary().trim();
        if (!existing.contains("AI Hardening Playbook:")) {
            String combined = existing.isEmpty() ? playbookBlock : existing + "\n" + playbookBlock;
            risk.setMitigationSummary(combined.length() > 2000 ? combined.substring(0, 2000) : combined);
        }
        if (risk.getStatus() == Status.OPEN) {
            risk.changeStatus(Status.IN_PROGRESS, now);
        }
        risk.setUpdatedAt(now);

        RiskComment comment = new RiskComment();
        comment.setRiskId(risk.getId());
        comment.setAuthorId(actor.getId());
        comment.setAuthorName(actor.getFullName());
        comment.setBody("Applied AI Remediation Steps for " + risk.getCode() + " -> " + asset + ".");
        comment.setCreatedAt(now);
        comments.save(comment);

        activity.record(actor, ActivityService.RISK_UPDATED,
                "Applied AI remediation guidance on " + risk.getCode(),
                "Hardening playbook applied for " + asset);
        snapshotService.recordToday();

        return new ApplyGuidanceResponse(
                RiskResponse.from(risk),
                steps,
                "Applied " + steps.size() + " AI hardening playbook steps to " + risk.getCode() + ".");
    }

    private List<String> buildAiRemediationSteps(Risk risk, String asset) {
        String lower = (risk.getTitle() + " " + risk.getCategory()).toLowerCase(Locale.ROOT);
        if (lower.contains("ransomware") || lower.contains("kerberos") || lower.contains("lateral") || lower.contains("ad")) {
            return List.of(
                    "Disable unconstrained Kerberos delegation on all non-Domain Controller accounts.",
                    "Rotate KRBTGT twice and enforce Tier-0 administrative isolation.",
                    "Apply immutable object-lock policies and separate IAM credentials for " + asset + " snapshots.");
        }
        if (lower.contains("sql") || lower.contains("injection") || lower.contains("prompt") || lower.contains("ai")) {
            return List.of(
                    "Enforce parameterized queries and strict input validation guardrails on " + asset + ".",
                    "Deploy WAF blocking signatures and least-privilege execution sandboxing.",
                    "Run automated SAST/DAST regression verification and monitor anomaly telemetry.");
        }
        return List.of(
                "Restrict lateral movement paths and enforce least-privilege access on " + asset + ".",
                "Deploy MFA / hardware-backed authentication and rotate privileged credentials.",
                "Apply immutable backup verification and continuous monitoring rules for " + asset + ".");
    }

    @Transactional
    public RiskResponse create(String actorSubject, RiskRequest req) {
        validate(req);
        User actor = actor(actorSubject);
        Instant now = Instant.now();
        Risk risk = new Risk(now);
        apply(risk, req, now);
        risk.setCreatedBy(actor);
        risks.saveAndFlush(risk);
        risk.setCode(String.format("RSK-%03d", risk.getId()));
        activity.record(actor, ActivityService.RISK_CREATED, risk.getCode() + " created",
                risk.getTitle() + " · " + risk.residualLevel() + " residual risk, owner " + risk.getOwner());
        if (risk.residualLevel() == Level.CRITICAL) {
            notifyCritical(risk, actor, risk.getCode() + " registered as Critical");
        }
        snapshotService.recordToday();
        return RiskResponse.from(risk);
    }

    @Transactional
    public RiskResponse update(String actorSubject, long id, RiskRequest req) {
        validate(req);
        User actor = actor(actorSubject);
        Risk risk = find(id);
        Status before = risk.getStatus();
        Level levelBefore = risk.residualLevel();
        Instant now = Instant.now();
        apply(risk, req, now);
        risk.setUpdatedAt(now);
        if (before != risk.getStatus()) {
            activity.record(actor, ActivityService.RISK_STATUS, risk.getCode() + " moved to " + label(risk.getStatus()),
                    risk.getTitle());
        } else {
            activity.record(actor, ActivityService.RISK_UPDATED, risk.getCode() + " updated",
                    risk.getTitle() + " · residual " + risk.residualScore() + " (" + risk.residualLevel() + ")");
        }
        if (levelBefore != Level.CRITICAL && risk.residualLevel() == Level.CRITICAL && risk.getStatus() != Status.CLOSED) {
            notifyCritical(risk, actor, risk.getCode() + " escalated to Critical");
        }
        snapshotService.recordToday();
        return RiskResponse.from(risk);
    }

    /** Everyone who can read the register hears about a critical residual risk (Settings can switch it off). */
    private void notifyCritical(Risk risk, User actor, String title) {
        notifications.notifyRoles(CRITICAL_ALERT_ROLES, actor == null ? null : actor.getId(), Notification.CRITICAL_RISK,
                title, risk.getTitle() + ". Residual score " + risk.residualScore() + " (Critical), owner " + risk.getOwner() + ".",
                risk.getCode(), "/risks?q=" + risk.getCode() + "&status=ALL");
    }

    private static final java.util.List<String> CRITICAL_ALERT_ROLES = java.util.List.of(
            com.nextrisk.auth.entity.Role.CISO, com.nextrisk.auth.entity.Role.GRC_ANALYST,
            com.nextrisk.auth.entity.Role.SOC_ANALYST, com.nextrisk.auth.entity.Role.EXEC_MGMT);

    @Transactional
    public void delete(String actorSubject, long id) {
        User actor = actor(actorSubject);
        Risk risk = find(id);
        risks.delete(risk);
        activity.record(actor, ActivityService.RISK_DELETED, risk.getCode() + " deleted", risk.getTitle());
        risks.flush();
        snapshotService.recordToday();
    }

    @Transactional(readOnly = true)
    public RiskOverview overview(int days) {
        if (!PERIODS.contains(days)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "days must be one of " + PERIODS);
        }
        List<Risk> all = risks.findAll();
        List<Risk> active = all.stream().filter(Risk::isActive).toList();
        RiskPosture now = RiskPosture.of(active);

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        RiskSnapshot previous = snapshots.findFirstByDateLessThanEqualOrderByDateDesc(today.minusDays(days))
                .orElse(null);
        List<TrendPoint> trend = snapshots.findByDateBetweenOrderByDateAsc(today.minusDays(days), today.minusDays(1))
                .stream().map(s -> new TrendPoint(s.getDate(), s.getRiskScore(), s.getActiveRisks()))
                .collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new));
        trend.add(new TrendPoint(today, now.riskScore(), now.activeRisks()));

        int[][] heatmap = new int[5][5];
        Map<Level, Integer> byInherent = new EnumMap<>(Level.class);
        for (Level l : Level.values()) {
            byInherent.put(l, 0);
        }
        for (Risk r : active) {
            heatmap[r.getResidualLikelihood() - 1][r.getResidualImpact() - 1]++;
            byInherent.merge(r.inherentLevel(), 1, Integer::sum);
        }
        Map<Status, Integer> byStatus = new EnumMap<>(Status.class);
        for (Status s : Status.values()) {
            byStatus.put(s, 0);
        }
        all.forEach(r -> byStatus.merge(r.getStatus(), 1, Integer::sum));

        List<RiskResponse> top = active.stream().sorted(BY_SEVERITY).limit(5).map(RiskResponse::from).toList();

        return new RiskOverview(days, risks.existsBySampleTrue(),
                now.activeRisks(), previous == null ? null : previous.getActiveRisks(),
                now.highRisks(), previous == null ? null : previous.getHighRisks(),
                now.criticalRisks(),
                now.riskScore(), previous == null ? null : previous.getRiskScore(),
                trend, heatmap, byStatus, byInherent, top);
    }

    /** CSV export of the whole register (RFC 4180 quoting). */
    @Transactional(readOnly = true)
    public String exportCsv() {
        StringBuilder out = new StringBuilder(
                "Code,Title,Category,Business service,Owner,Likelihood,Impact,Inherent score,Inherent level,"
                        + "Residual likelihood,Residual impact,Residual score,Residual level,Treatment,Status,Sample,"
                        + "Created at,Updated at\r\n");
        for (Risk r : risks.findAllByOrderByIdAsc()) {
            out.append(String.join(",", csv(r.getCode()), csv(r.getTitle()), csv(r.getCategory()),
                    csv(r.getBusinessService()), csv(r.getOwner()), String.valueOf(r.getLikelihood()),
                    String.valueOf(r.getImpact()), String.valueOf(r.inherentScore()), r.inherentLevel().name(),
                    String.valueOf(r.getResidualLikelihood()), String.valueOf(r.getResidualImpact()),
                    String.valueOf(r.residualScore()), r.residualLevel().name(), r.getTreatment().name(),
                    r.getStatus().name(), String.valueOf(r.isSample()), r.getCreatedAt().toString(),
                    r.getUpdatedAt().toString())).append("\r\n");
        }
        return out.toString();
    }

    private static String csv(String value) {
        if (value == null) {
            return "";
        }
        // Neutralise spreadsheet formula injection, then quote.
        String v = value;
        if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0) {
            v = "'" + v;
        }
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }

    private static void validate(RiskRequest req) {
        if (req.residualLikelihood() * req.residualImpact() > req.likelihood() * req.impact()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Residual risk cannot be higher than inherent risk");
        }
    }

    private static void apply(Risk risk, RiskRequest req, Instant now) {
        risk.setTitle(req.title().trim());
        risk.setDescription(trimOrNull(req.description()));
        risk.setCategory(req.category().trim());
        risk.setDetectionSource(trimOrNull(req.detectionSource()));
        risk.setThreatSource(trimOrNull(req.threatSource()));
        risk.setAffectedAsset(trimOrNull(req.affectedAsset()));
        risk.setVulnerabilityRef(trimOrNull(req.vulnerabilityRef()));
        risk.setBusinessService(req.businessService().trim());
        risk.setOwner(req.owner().trim());
        risk.setLikelihood(req.likelihood());
        risk.setImpact(req.impact());
        risk.setExistingControls(trimOrNull(req.existingControls()));
        risk.setControlEffectiveness(req.controlEffectiveness());
        risk.setResidualLikelihood(req.residualLikelihood());
        risk.setResidualImpact(req.residualImpact());
        risk.setWithinAppetite(req.withinAppetite());
        risk.setEstimatedFinancialExposure(req.estimatedFinancialExposure());
        risk.setTreatment(req.treatment());
        risk.setActionPlanId(trimOrNull(req.actionPlanId()));
        risk.setMitigationSummary(trimOrNull(req.mitigationSummary()));
        risk.setActionOwner(trimOrNull(req.actionOwner()));
        risk.setTreatmentDueDate(req.treatmentDueDate());
        risk.setReviewFrequency(req.reviewFrequency());
        risk.setNextReviewDate(req.nextReviewDate());
        risk.setNotes(trimOrNull(req.notes()));
        risk.changeStatus(req.status(), now);
    }

    private static String trimOrNull(String v) {
        if (v == null) return null;
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }

    private static double pct1(long part, long total) {
        if (total == 0) return 0.0;
        return Math.round((part * 1000.0) / total) / 10.0;
    }

    private static boolean matchesSearch(Risk r, String needle) {
        return contains(r.getCode(), needle) || contains(r.getTitle(), needle)
                || contains(r.getDescription(), needle) || contains(r.getCategory(), needle)
                || contains(r.getOwner(), needle) || contains(r.getBusinessService(), needle)
                || contains(r.getAffectedAsset(), needle) || contains(r.getVulnerabilityRef(), needle)
                || contains(r.getActionPlanId(), needle);
    }

    private static boolean contains(String v, String needle) {
        return v != null && v.toLowerCase(Locale.ROOT).contains(needle);
    }

    private static List<String> buildAiRecommendations(Risk r) {
        List<String> recs = new ArrayList<>();
        String text = ((r.getTitle() == null ? "" : r.getTitle()) + " "
                + (r.getCategory() == null ? "" : r.getCategory())).toLowerCase(Locale.ROOT);
        if (text.contains("sql") || text.contains("injection") || text.contains("prompt")) {
            recs.add("Enforce parameterized queries and strict input/output validation guardrails.");
            recs.add("Apply WAF / ingress anomaly filtering rules on exposed endpoints.");
        } else if (text.contains("mfa") || text.contains("identity") || text.contains("credential")) {
            recs.add("Enforce phishing-resistant MFA (FIDO2 / WebAuthn) for all privileged accounts.");
            recs.add("Enable continuous session risk evaluation and short-lived access tokens.");
        } else if (text.contains("ransomware") || text.contains("malware")) {
            recs.add("Enforce immutable air-gapped backups and Tier-0 administrative isolation.");
            recs.add("Verify EDR telemetry coverage and automated containment playbooks.");
        } else {
            recs.add("Review and harden existing controls on " + (r.getAffectedAsset() != null ? r.getAffectedAsset() : r.getBusinessService()) + ".");
            recs.add("Validate automated monitoring and alerting coverage for " + r.getCategory() + ".");
        }
        if (r.getMitigationSummary() != null && !r.getMitigationSummary().isBlank()) {
            recs.add("Track remediation action plan" + (r.getActionPlanId() != null ? " (" + r.getActionPlanId() + ")" : "") + " to target closure.");
        } else {
            recs.add("Assign a formal mitigation action plan and target due date.");
        }
        return recs;
    }

    private Risk find(long id) {
        return risks.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Risk not found"));
    }

    private User actor(String subject) {
        return users.findById(AuthService.userIdFrom(subject))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication is required"));
    }

    private static String label(Status s) {
        return switch (s) {
            case OPEN -> "Open";
            case IN_PROGRESS -> "In progress";
            case CLOSED -> "Closed";
        };
    }
}
