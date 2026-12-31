package com.nextrisk.exceptionwaiver.service;

import com.nextrisk.activity.ActivityService;
import com.nextrisk.auth.entity.User;
import com.nextrisk.auth.repository.UserRepository;
import com.nextrisk.common.ApiException;
import com.nextrisk.exceptionwaiver.RiskExceptionEnums.CompensatingStatus;
import com.nextrisk.exceptionwaiver.RiskExceptionEnums.ExceptionFramework;
import com.nextrisk.exceptionwaiver.RiskExceptionEnums.ExceptionSeverity;
import com.nextrisk.exceptionwaiver.RiskExceptionEnums.ExceptionStatus;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.AiGovernanceCheckResponse;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.AiGovernanceFinding;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.ApprovalQueueCardResponse;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.ApprovalStepItem;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.BatchActionResultResponse;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.CompensatingControlUpdateRequest;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.CompensatingMatrixRow;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.CountPctBucket;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.ExceptionCreateRequest;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.ExceptionOverviewResponse;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.ExceptionPageResponse;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.ExceptionResponse;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.ExceptionUpdateRequest;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.ExpiryAlert;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.RejectOpenCapRequest;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.StageUpdateRequest;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.TraceabilityRow;
import com.nextrisk.exceptionwaiver.dto.RiskExceptionDtos.TraceabilityTabResponse;
import com.nextrisk.exceptionwaiver.entity.RiskException;
import com.nextrisk.exceptionwaiver.repository.RiskExceptionRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RiskExceptionService {

    private static final Pattern CODE_NUM_PATTERN = Pattern.compile("(\\d+)$");

    private final RiskExceptionRepository repo;
    private final UserRepository users;
    private final ActivityService activity;

    public RiskExceptionService(
            RiskExceptionRepository repo,
            UserRepository users,
            ActivityService activity) {
        this.repo = repo;
        this.users = users;
        this.activity = activity;
    }

    @Transactional
    public ExceptionOverviewResponse overview() {
        ensureSeeded();
        List<RiskException> all = repo.findAllByOrderByExceptionCodeAsc();
        long total = all.size();

        long active = all.stream()
                .filter(e -> e.getStatus() == ExceptionStatus.ACTIVE || e.getStatus() == ExceptionStatus.EXPIRING_SOON)
                .count();
        long expiringSoon = all.stream().filter(e -> e.getStatus() == ExceptionStatus.EXPIRING_SOON).count();
        long requested = all.stream().filter(e -> e.getStatus() == ExceptionStatus.REQUESTED).count();
        long grcReview = all.stream().filter(e -> e.getStatus() == ExceptionStatus.GRC_REVIEW).count();
        long pendingSignOff = all.stream().filter(e -> e.getStatus() == ExceptionStatus.PENDING_APPROVAL).count();
        long pendingTotal = requested + grcReview + pendingSignOff;
        long activeWaiverOnly = all.stream().filter(e -> e.getStatus() == ExceptionStatus.ACTIVE).count();
        long expiredClosed = all.stream()
                .filter(e -> e.getStatus() == ExceptionStatus.EXPIRED || e.getStatus() == ExceptionStatus.REVOKED_CLOSED)
                .count();

        long highCritExposure = all.stream()
                .filter(e -> (e.getStatus() == ExceptionStatus.ACTIVE || e.getStatus() == ExceptionStatus.EXPIRING_SOON)
                        && (e.getSeverity() == ExceptionSeverity.CRITICAL || e.getSeverity() == ExceptionSeverity.HIGH))
                .count();

        List<RiskException> activeOrPending = all.stream()
                .filter(e -> e.getStatus() != ExceptionStatus.EXPIRED && e.getStatus() != ExceptionStatus.REVOKED_CLOSED)
                .toList();
        long verifiedComp = activeOrPending.stream()
                .filter(e -> e.getCompensatingStatus() == CompensatingStatus.VERIFIED)
                .count();
        int compVerifiedPct = activeOrPending.isEmpty() ? 100 : pct(verifiedComp, activeOrPending.size());

        long escalatedOrOverdue = all.stream()
                .filter(e -> e.getStatus() == ExceptionStatus.EXPIRED
                        || (e.getFallbackCapCode() != null && !e.getFallbackCapCode().isBlank()
                                && e.getStatus() != ExceptionStatus.REVOKED_CLOSED))
                .count();

        long critCount = all.stream().filter(e -> e.getSeverity() == ExceptionSeverity.CRITICAL).count();
        long highCount = all.stream().filter(e -> e.getSeverity() == ExceptionSeverity.HIGH).count();
        long medCount = all.stream().filter(e -> e.getSeverity() == ExceptionSeverity.MEDIUM).count();
        long lowCount = all.stream().filter(e -> e.getSeverity() == ExceptionSeverity.LOW).count();

        List<CountPctBucket> pipeline = List.of(
                new CountPctBucket("REQUESTED", "Requested", requested, pct(requested, total)),
                new CountPctBucket("GRC_REVIEW", "GRC Review", grcReview, pct(grcReview, total)),
                new CountPctBucket("PENDING_APPROVAL", "Pending Sign-off", pendingSignOff, pct(pendingSignOff, total)),
                new CountPctBucket("ACTIVE", "Active Waiver", activeWaiverOnly, pct(activeWaiverOnly, total)),
                new CountPctBucket("EXPIRING_SOON", "Expiring Soon", expiringSoon, pct(expiringSoon, total)),
                new CountPctBucket("EXPIRED_CLOSED", "Expired / Closed", expiredClosed, pct(expiredClosed, total)));

        List<CountPctBucket> fwBreakdown = Arrays.stream(ExceptionFramework.values())
                .map(fw -> {
                    long cnt = all.stream().filter(e -> e.getFramework() == fw).count();
                    return new CountPctBucket(fw.name(), fw.getLabel(), cnt, pct(cnt, total));
                })
                .toList();

        List<ExpiryAlert> watchlist = buildWatchlist(all);

        return new ExceptionOverviewResponse(
                active,
                expiringSoon,
                pendingTotal,
                highCritExposure,
                compVerifiedPct,
                escalatedOrOverdue,
                critCount,
                highCount,
                medCount,
                lowCount,
                pipeline,
                fwBreakdown,
                watchlist);
    }

    @Transactional
    public ExceptionPageResponse listExceptions(
            String search,
            ExceptionStatus status,
            ExceptionFramework framework,
            ExceptionSeverity severity,
            int page,
            int size) {
        ensureSeeded();
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        String q = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);

        List<RiskException> filtered = repo.findAllByOrderByExceptionCodeAsc().stream()
                .filter(e -> status == null || e.getStatus() == status)
                .filter(e -> framework == null || e.getFramework() == framework)
                .filter(e -> severity == null || e.getSeverity() == severity)
                .filter(e -> q.isEmpty() || matchesSearch(e, q))
                .toList();

        long totalElements = filtered.size();
        int totalPages = totalElements == 0 ? 1 : (int) Math.ceil(totalElements / (double) safeSize);
        int from = Math.min(safePage * safeSize, filtered.size());
        int to = Math.min(from + safeSize, filtered.size());

        List<ExceptionResponse> content = filtered.subList(from, to).stream()
                .map(this::toResponse)
                .toList();
        return new ExceptionPageResponse(content, safePage, safeSize, totalElements, totalPages);
    }

    @Transactional
    public ExceptionResponse getException(Long id) {
        ensureSeeded();
        return toResponse(findException(id));
    }

    @Transactional
    public ExceptionResponse createException(Long actorId, ExceptionCreateRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        RiskException e = new RiskException();
        e.setExceptionCode(nextExceptionCode());
        e.setTitle(req.title().trim());
        e.setDeviationSummary(req.businessJustification() == null ? "" : truncate(req.businessJustification().trim(), 200));
        e.setFramework(req.framework());
        parseControlAndPolicy(e, req.linkedControlOrPolicy());
        e.setAffectedAsset(req.affectedAsset() == null ? "" : req.affectedAsset().trim());
        e.setLinkedRiskId(req.linkedRiskId() == null ? "" : req.linkedRiskId().trim());
        e.setSeverity(req.severity());
        e.setResidualRisk(req.severity() == ExceptionSeverity.CRITICAL ? ExceptionSeverity.HIGH : ExceptionSeverity.MEDIUM);
        e.setStatus(ExceptionStatus.PENDING_APPROVAL);
        e.setLifecycleStep(1);
        e.setApprovalStep(2);
        e.setOwner(req.owner().trim());
        e.setExecutiveApprover("CISO");
        e.setRenewalsUsed(0);
        e.setMaxRenewals(2);
        int days = req.requestedDurationDays() == null ? 60 : req.requestedDurationDays();
        e.setRequestedDurationDays(days);
        e.setExpiryDate(LocalDate.now(ZoneOffset.UTC).plusDays(days));
        e.setDaysRemaining(days);
        e.setBusinessJustification(req.businessJustification() == null ? "" : req.businessJustification().trim());
        e.setTechnicalRootCause(req.technicalRootCause() == null ? "" : req.technicalRootCause().trim());
        e.setCompensatingControl(req.compensatingControl() == null ? "" : req.compensatingControl().trim());
        e.setCompensatingStatus(req.compensatingControl() != null && !req.compensatingControl().isBlank()
                ? CompensatingStatus.PARTIAL : CompensatingStatus.MISSING);

        RiskException saved = repo.save(e);
        activity.record(actor, ActivityService.RISK_EXCEPTION_UPDATED,
                "Requested exception " + saved.getExceptionCode(), saved.getTitle());
        return toResponse(saved);
    }

    @Transactional
    public ExceptionResponse updateException(Long actorId, Long id, ExceptionUpdateRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        RiskException e = findException(id);
        if (req.title() != null && !req.title().isBlank()) e.setTitle(req.title().trim());
        if (req.framework() != null) e.setFramework(req.framework());
        if (req.linkedControl() != null) e.setLinkedControl(req.linkedControl().trim());
        if (req.linkedPolicy() != null) e.setLinkedPolicy(req.linkedPolicy().trim());
        if (req.affectedAsset() != null) e.setAffectedAsset(req.affectedAsset().trim());
        if (req.linkedRiskId() != null) e.setLinkedRiskId(req.linkedRiskId().trim());
        if (req.severity() != null) e.setSeverity(req.severity());
        if (req.owner() != null && !req.owner().isBlank()) e.setOwner(req.owner().trim());
        if (req.executiveApprover() != null && !req.executiveApprover().isBlank()) e.setExecutiveApprover(req.executiveApprover().trim());
        if (req.businessJustification() != null) e.setBusinessJustification(req.businessJustification().trim());
        if (req.technicalRootCause() != null) e.setTechnicalRootCause(req.technicalRootCause().trim());
        if (req.compensatingControl() != null) e.setCompensatingControl(req.compensatingControl().trim());

        RiskException saved = repo.save(e);
        activity.record(actor, ActivityService.RISK_EXCEPTION_UPDATED,
                "Updated exception " + saved.getExceptionCode(), saved.getTitle());
        return toResponse(saved);
    }

    @Transactional
    public void deleteException(Long actorId, Long id) {
        ensureSeeded();
        User actor = loadActor(actorId);
        RiskException e = findException(id);
        String code = e.getExceptionCode();
        String title = e.getTitle();
        repo.delete(e);
        activity.record(actor, ActivityService.RISK_EXCEPTION_UPDATED,
                "Deleted exception " + code, title);
    }

    @Transactional
    public ExceptionResponse updateStage(Long actorId, Long id, StageUpdateRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        RiskException e = findException(id);
        e.setStatus(req.status());
        e.setLifecycleStep(req.status().getStepOrder());
        if (req.status() == ExceptionStatus.ACTIVE) {
            e.setApprovalStep(4);
        } else if (req.status() == ExceptionStatus.GRC_REVIEW) {
            e.setApprovalStep(2);
        } else if (req.status() == ExceptionStatus.PENDING_APPROVAL) {
            e.setApprovalStep(3);
        }
        RiskException saved = repo.save(e);
        activity.record(actor, ActivityService.RISK_EXCEPTION_UPDATED,
                "Moved " + saved.getExceptionCode() + " to " + req.status().getLabel(), saved.getTitle());
        return toResponse(saved);
    }

    @Transactional
    public ExceptionResponse approveWaiver(Long actorId, Long id) {
        ensureSeeded();
        User actor = loadActor(actorId);
        RiskException e = findException(id);
        e.setStatus(ExceptionStatus.ACTIVE);
        e.setLifecycleStep(4);
        e.setApprovalStep(4);
        if (e.getDaysRemaining() <= 0) {
            e.setDaysRemaining(e.getRequestedDurationDays());
            e.setExpiryDate(LocalDate.now(ZoneOffset.UTC).plusDays(e.getRequestedDurationDays()));
        }
        RiskException saved = repo.save(e);
        activity.record(actor, ActivityService.RISK_EXCEPTION_UPDATED,
                "Approved waiver " + saved.getExceptionCode(), saved.getTitle());
        return toResponse(saved);
    }

    @Transactional
    public ExceptionResponse renewWaiver(Long actorId, Long id) {
        ensureSeeded();
        User actor = loadActor(actorId);
        RiskException e = findException(id);
        if (e.getRenewalsUsed() >= e.getMaxRenewals()) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Renewal cap reached (" + e.getRenewalsUsed() + "/" + e.getMaxRenewals()
                            + ") — escalate to Remediation CAP instead");
        }
        e.setRenewalsUsed(e.getRenewalsUsed() + 1);
        LocalDate base = e.getExpiryDate() == null ? LocalDate.now(ZoneOffset.UTC) : e.getExpiryDate();
        e.setExpiryDate(base.plusDays(30));
        e.setDaysRemaining(Math.max(0, e.getDaysRemaining()) + 30);
        e.setStatus(ExceptionStatus.ACTIVE);
        e.setLifecycleStep(4);
        RiskException saved = repo.save(e);
        activity.record(actor, ActivityService.RISK_EXCEPTION_UPDATED,
                "Renewed " + saved.getExceptionCode() + " (+30 days)",
                "Renewals used: " + saved.getRenewalsUsed() + "/" + saved.getMaxRenewals());
        return toResponse(saved);
    }

    @Transactional
    public ExceptionResponse rejectAndOpenCap(Long actorId, Long id, RejectOpenCapRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        RiskException e = findException(id);
        e.setStatus(ExceptionStatus.REVOKED_CLOSED);
        e.setLifecycleStep(5);
        if (e.getFallbackCapCode() == null || e.getFallbackCapCode().isBlank()) {
            e.setFallbackCapCode(nextFallbackCapCode());
        }
        RiskException saved = repo.save(e);
        activity.record(actor, ActivityService.RISK_EXCEPTION_UPDATED,
                "Rejected " + saved.getExceptionCode() + " & opened " + saved.getFallbackCapCode(),
                req != null && req.reason() != null ? req.reason() : saved.getTitle());
        return toResponse(saved);
    }

    @Transactional
    public ExceptionResponse escalateToCap(Long actorId, Long id) {
        ensureSeeded();
        User actor = loadActor(actorId);
        RiskException e = findException(id);
        if (e.getFallbackCapCode() == null || e.getFallbackCapCode().isBlank()) {
            e.setFallbackCapCode(nextFallbackCapCode());
        }
        RiskException saved = repo.save(e);
        activity.record(actor, ActivityService.RISK_EXCEPTION_UPDATED,
                "Escalated " + saved.getExceptionCode() + " to " + saved.getFallbackCapCode(),
                saved.getTitle());
        return toResponse(saved);
    }

    @Transactional
    public ExceptionResponse revokeAndClose(Long actorId, Long id) {
        ensureSeeded();
        User actor = loadActor(actorId);
        RiskException e = findException(id);
        e.setStatus(ExceptionStatus.REVOKED_CLOSED);
        e.setLifecycleStep(5);
        e.setDaysRemaining(0);
        RiskException saved = repo.save(e);
        activity.record(actor, ActivityService.RISK_EXCEPTION_UPDATED,
                "Revoked & closed " + saved.getExceptionCode(), saved.getTitle());
        return toResponse(saved);
    }

    @Transactional
    public ExceptionResponse updateCompensatingControl(Long actorId, Long id, CompensatingControlUpdateRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        RiskException e = findException(id);
        e.setCompensatingStatus(req.status());
        if (req.note() != null && !req.note().isBlank()) {
            e.setCompensatingControl(req.note().trim());
        }
        RiskException saved = repo.save(e);
        activity.record(actor, ActivityService.RISK_EXCEPTION_UPDATED,
                "Updated compensating control on " + saved.getExceptionCode() + " -> " + req.status().getLabel(),
                saved.getTitle());
        return toResponse(saved);
    }

    @Transactional
    public String generateWaiverBriefMarkdown(Long id) {
        ensureSeeded();
        RiskException e = findException(id);
        StringBuilder md = new StringBuilder();
        md.append("# ").append(e.getExceptionCode()).append(" — ").append(e.getTitle()).append("\n\n");
        md.append("- **Status:** ").append(e.getStatus().getLabel()).append("\n");
        md.append("- **Severity:** ").append(e.getSeverity().getLabel())
                .append(" (Residual Risk: ").append(e.getResidualRisk().getLabel()).append(")\n");
        md.append("- **Framework:** ").append(e.getFramework().getLabel()).append("\n");
        md.append("- **Owner / Requester:** ").append(e.getOwner()).append("\n");
        md.append("- **Executive Approver:** ").append(e.getExecutiveApprover()).append("\n");
        md.append("- **Renewals Used:** ").append(e.getRenewalsUsed()).append(" / ").append(e.getMaxRenewals()).append("\n");
        md.append("- **Expiry:** ").append(e.getExpiryDate()).append(" (").append(formatCountdown(e)).append(")\n\n");

        md.append("## Business Justification & Technical Root Cause\n\n");
        md.append("- **Justification:** ").append(e.getBusinessJustification()).append("\n");
        md.append("- **Root Cause:** ").append(e.getTechnicalRootCause()).append("\n\n");

        md.append("## Compensating Control (").append(e.getCompensatingStatus().getLabel()).append(")\n\n");
        md.append(e.getCompensatingControl()).append("\n\n");

        md.append("## Linked GRC Entities\n\n");
        md.append("- **Control:** ").append(e.getLinkedControl()).append("\n");
        md.append("- **Policy:** ").append(e.getLinkedPolicy()).append("\n");
        md.append("- **Risk:** ").append(e.getLinkedRiskId()).append("\n");
        md.append("- **Asset:** ").append(e.getAffectedAsset()).append("\n");
        md.append("- **Evidence:** ").append(blankToNone(e.getLinkedEvidenceCode())).append("\n");
        md.append("- **Fallback CAP:** ").append(blankToNone(e.getFallbackCapCode())).append("\n");
        return md.toString();
    }

    @Transactional
    public List<ApprovalQueueCardResponse> approvalQueue() {
        ensureSeeded();
        return repo.findAllByOrderByExceptionCodeAsc().stream()
                .filter(e -> e.getStatus() == ExceptionStatus.REQUESTED
                        || e.getStatus() == ExceptionStatus.GRC_REVIEW
                        || e.getStatus() == ExceptionStatus.PENDING_APPROVAL
                        || e.getStatus() == ExceptionStatus.EXPIRING_SOON)
                .map(this::toApprovalCard)
                .toList();
    }

    @Transactional
    public List<CompensatingMatrixRow> compensatingControlsMatrix() {
        ensureSeeded();
        return repo.findAllByOrderByExceptionCodeAsc().stream()
                .filter(e -> e.getStatus() != ExceptionStatus.EXPIRED && e.getStatus() != ExceptionStatus.REVOKED_CLOSED)
                .map(e -> new CompensatingMatrixRow(
                        e.getId(),
                        e.getExceptionCode(),
                        e.getOwner(),
                        e.getLinkedControl(),
                        e.getTitle(),
                        e.getCompensatingControl(),
                        e.getLinkedEvidenceCode(),
                        e.getCompensatingStatus(),
                        e.getCompensatingStatus().getLabel(),
                        e.getResidualRisk(),
                        e.getResidualRisk().getLabel()))
                .toList();
    }

    @Transactional
    public TraceabilityTabResponse traceability() {
        ensureSeeded();
        List<TraceabilityRow> matrix = repo.findAllByOrderByExceptionCodeAsc().stream()
                .map(e -> new TraceabilityRow(
                        e.getId(),
                        e.getExceptionCode(),
                        e.getLinkedControl(),
                        e.getLinkedPolicy(),
                        e.getLinkedRiskId(),
                        e.getAffectedAsset(),
                        e.getFallbackCapCode(),
                        e.getStatus(),
                        e.getStatus().getLabel()))
                .toList();

        List<Map<String, Object>> trail = activity.recent(15).stream()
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
        return new TraceabilityTabResponse(matrix, trail);
    }

    @Transactional
    public AiGovernanceCheckResponse aiGovernanceCheck() {
        ensureSeeded();
        List<RiskException> all = repo.findAllByOrderByExceptionCodeAsc();
        List<AiGovernanceFinding> findings = new ArrayList<>();

        all.stream()
                .filter(e -> e.getRenewalsUsed() >= e.getMaxRenewals()
                        && e.getStatus() != ExceptionStatus.REVOKED_CLOSED)
                .findFirst()
                .ifPresent(e -> findings.add(new AiGovernanceFinding(
                        "Renewal Fatigue", "CRITICAL",
                        "[Renewal Fatigue] " + e.getExceptionCode() + " (" + e.getTitle() + ")",
                        "Reached " + e.getRenewalsUsed() + "/" + e.getMaxRenewals() + " renewal limit under "
                                + e.getLinkedControl() + ". Permanent patching via " + blankToNone(e.getFallbackCapCode())
                                + " is mandatory before " + e.getExpiryDate() + ".")));

        all.stream()
                .filter(e -> e.getStatus() == ExceptionStatus.EXPIRING_SOON)
                .findFirst()
                .ifPresent(e -> findings.add(new AiGovernanceFinding(
                        "Expiring Soon", "WARNING",
                        "[Expiring Soon] " + e.getExceptionCode() + " (" + e.getTitle() + ") & Overdue Waivers",
                        e.getExceptionCode() + " expires in " + e.getDaysRemaining()
                                + " days; overdue exceptions require immediate CAP escalation.")));

        all.stream()
                .filter(e -> e.getCompensatingStatus() != CompensatingStatus.VERIFIED
                        && e.getStatus() != ExceptionStatus.REVOKED_CLOSED)
                .findFirst()
                .ifPresent(e -> findings.add(new AiGovernanceFinding(
                        "Compensating Control Gap", "HIGH",
                        "[Compensating Control Gap] " + e.getExceptionCode() + " (" + e.getTitle() + ")",
                        "Compensating control evidence (" + blankToNone(e.getLinkedEvidenceCode())
                                + ") requires re-verification for " + e.getLinkedControl() + ".")));

        return new AiGovernanceCheckResponse("AI Risk & Expiry Governance Check", findings);
    }

    @Transactional
    public BatchActionResultResponse sendExpiryReminders(Long actorId) {
        ensureSeeded();
        User actor = loadActor(actorId);
        List<String> codes = new ArrayList<>();
        for (RiskException e : repo.findAllByOrderByExceptionCodeAsc()) {
            if (e.getStatus() == ExceptionStatus.EXPIRING_SOON || e.getStatus() == ExceptionStatus.EXPIRED) {
                e.setRemindersSent(e.getRemindersSent() + 1);
                repo.save(e);
                codes.add(e.getExceptionCode());
            }
        }
        activity.record(actor, ActivityService.RISK_EXCEPTION_UPDATED,
                "Sent expiry reminders for " + codes.size() + " waivers", String.join(", ", codes));
        return new BatchActionResultResponse(codes.size(), codes, Instant.now(),
                "Dispatched expiry reminders for " + codes.size() + " expiring/overdue waivers.");
    }

    @Transactional
    public BatchActionResultResponse autoCreateCapForOverdue(Long actorId) {
        ensureSeeded();
        User actor = loadActor(actorId);
        List<String> codes = new ArrayList<>();
        for (RiskException e : repo.findAllByOrderByExceptionCodeAsc()) {
            if (e.getStatus() == ExceptionStatus.EXPIRED) {
                if (e.getFallbackCapCode() == null || e.getFallbackCapCode().isBlank()) {
                    e.setFallbackCapCode(nextFallbackCapCode());
                }
                repo.save(e);
                codes.add(e.getExceptionCode() + "->" + e.getFallbackCapCode());
            }
        }
        activity.record(actor, ActivityService.RISK_EXCEPTION_UPDATED,
                "Auto-created CAP links for " + codes.size() + " overdue waivers", String.join(", ", codes));
        return new BatchActionResultResponse(codes.size(), codes, Instant.now(),
                "Verified/created fallback Remediation CAP tasks for " + codes.size() + " overdue waivers.");
    }

    @Transactional
    public String exportCsv() {
        ensureSeeded();
        StringBuilder sb = new StringBuilder();
        sb.append("Exception ID,Title,Framework,Linked Control,Linked Policy,Affected Asset,Linked Risk,Severity,Compensating Control,Expiry Countdown,Status,Fallback CAP\n");
        for (RiskException e : repo.findAllByOrderByExceptionCodeAsc()) {
            sb.append(csv(e.getExceptionCode())).append(',')
                    .append(csv(e.getTitle())).append(',')
                    .append(csv(e.getFramework().getLabel())).append(',')
                    .append(csv(e.getLinkedControl())).append(',')
                    .append(csv(e.getLinkedPolicy())).append(',')
                    .append(csv(e.getAffectedAsset())).append(',')
                    .append(csv(e.getLinkedRiskId())).append(',')
                    .append(csv(e.getSeverity().getLabel())).append(',')
                    .append(csv(e.getCompensatingStatus().getLabel())).append(',')
                    .append(csv(formatCountdown(e))).append(',')
                    .append(csv(e.getStatus().getLabel())).append(',')
                    .append(csv(blankToNone(e.getFallbackCapCode()))).append('\n');
        }
        return sb.toString();
    }

    // --- Seed 12 realistic waivers matching the 8 TRUVIA Risk Exceptions screens ---

    private void ensureSeeded() {
        if (repo.count() > 0) {
            return;
        }
        seed("EXC-001", "Vendor SLA Remediation Window Waiver (PayGate)",
                "Third-party supplier patch SLA extended from 14d to 45d",
                ExceptionFramework.THIRD_PARTY_SLA, "ISO-A.5.19", "POL-006", "AST-014 Vendor-Portal-SaaS", "RSK-018",
                "EVD-016", "CAP-049", ExceptionSeverity.HIGH, ExceptionSeverity.MEDIUM,
                ExceptionStatus.EXPIRING_SOON, 4, 1, "GRC Manager", "CISO", 1, 2, 45,
                LocalDate.of(2026, 12, 14), 7,
                "Tier-1 payment vendor requires 45-day maintenance window for API v4 migration; switching providers would disrupt checkout.",
                "Legacy vendor contract predates updated 2026 TPSP security addendum.",
                "Enhanced SIEM API anomaly monitoring & restricted OAuth token scope", CompensatingStatus.VERIFIED);

        seed("EXC-002", "DB-CardVault Patch Deferral (CVE-2024-3888)",
                "Deferred quarterly database kernel patch beyond 30-day PCI SLA",
                ExceptionFramework.PCI_DSS_V4, "PCI-Req-6.3.3", "POL-004", "AST-004 DB-CardVault", "RSK-004",
                "EVD-014", "CAP-014", ExceptionSeverity.CRITICAL, ExceptionSeverity.HIGH,
                ExceptionStatus.EXPIRING_SOON, 4, 4, "DBA / Cloud Sec", "CISO", 2, 2, 30,
                LocalDate.of(2026, 12, 12), 5,
                "Peak holiday transaction freeze prevents primary database cluster reboot until Dec 12 maintenance window.",
                "Kernel patch requires full HA cluster failover outside peak settlement hours.",
                "Strict CDE micro-segmentation + DB firewall virtual patching enabled", CompensatingStatus.VERIFIED);

        seed("EXC-003", "API-Payment-Srv SAST Strict-Mode Bypass",
                "Temporary waiver for legacy XML parser warning in CI/CD gate",
                ExceptionFramework.ISO_27001, "ISO-A.8.28", "POL-010", "AST-001 API-Payment-Srv", "RSK-001",
                "EVD-002", "", ExceptionSeverity.HIGH, ExceptionSeverity.MEDIUM,
                ExceptionStatus.ACTIVE, 4, 4, "DevOps Lead", "CISO", 0, 2, 60,
                LocalDate.of(2027, 1, 18), 42,
                "Legacy XML settlement library scheduled for deprecation in Q1 2027.",
                "False-positive SAST rule triggers on internal schema validator.",
                "WAF OWASP CRS #942100 blocking mode + manual AppSec code sign-off", CompensatingStatus.VERIFIED);

        seed("EXC-004", "Legacy TLS 1.1 Partner Gateway Support",
                "Permits TLS 1.1 cipher suite on isolated B2B partner ingress",
                ExceptionFramework.PCI_DSS_V4, "PCI-Req-4.2.1", "POL-009", "AST-012 Web-Gateway-02", "RSK-005",
                "EVD-004", "CAP-021", ExceptionSeverity.HIGH, ExceptionSeverity.HIGH,
                ExceptionStatus.ACTIVE, 4, 4, "NetSec Engineering", "CISO", 1, 2, 60,
                LocalDate.of(2027, 1, 4), 28,
                "Two regional clearing banks upgrading legacy payment gateways to TLS 1.3 in January.",
                "Partner HSM firmware does not yet support TLS 1.3 handshake.",
                "IP-allowlisted dedicated DMZ proxy + WAF virtual patch inspection", CompensatingStatus.PARTIAL);

        seed("EXC-005", "Legacy ERP Service Account MFA Bypass",
                "Non-interactive ERP batch account exempted from interactive MFA",
                ExceptionFramework.ISO_27001, "ISO-A.8.5", "POL-002", "AST-019 ERP-Finance-01", "RSK-007",
                "EVD-005", "", ExceptionSeverity.HIGH, ExceptionSeverity.MEDIUM,
                ExceptionStatus.PENDING_APPROVAL, 3, 4, "IAM Architect", "CISO", 0, 2, 60,
                LocalDate.of(2027, 2, 5), 60,
                "ERP 2018 batch connector does not support OAuth2/FIDO2 interactive prompts.",
                "Legacy on-prem ERP connector uses Kerberos service principal.",
                "Source-IP network ACL restriction + 24-character vaulted PAM rotation", CompensatingStatus.VERIFIED);

        seed("EXC-006", "Dev/Staging CDE Log Retention Reduced to 90d",
                "Non-production staging logs retained 90 days instead of 365 days",
                ExceptionFramework.ISO_27001, "ISO-A.8.15", "POL-008", "AST-025 SIEM-Core-01", "RSK-012",
                "EVD-003", "", ExceptionSeverity.MEDIUM, ExceptionSeverity.LOW,
                ExceptionStatus.GRC_REVIEW, 2, 2, "SOC Lead", "CISO", 0, 2, 90,
                LocalDate.of(2027, 3, 7), 90,
                "Optimizes SIEM storage costs by 35% on non-production staging clusters.",
                "Staging environments contain synthetic test data only.",
                "Synthetic test data only (zero real PAN/PII) verified via DLP scan", CompensatingStatus.VERIFIED);

        seed("EXC-007", "Support-Jump-01 Emergency Patch Delay",
                "ScreenConnect gateway patch delayed past 7-day Critical SLA",
                ExceptionFramework.PCI_DSS_V4, "PCI-Req-11.3", "POL-004", "AST-027 Support-Jump-01", "RSK-008",
                "", "CAP-022", ExceptionSeverity.CRITICAL, ExceptionSeverity.CRITICAL,
                ExceptionStatus.EXPIRED, 5, 4, "IT Operations", "CISO", 1, 2, 14,
                LocalDate.of(2026, 12, 3), -4,
                "Support team required continuity during regional bank migration.",
                "Unpatched ScreenConnect build caused Q4 ASV failure.",
                "Pending isolation and emergency hotfix", CompensatingStatus.MISSING);

        seed("EXC-008", "Backup-NAS-02 Unverified AES-256 Header",
                "Legacy backup script lacks automated cipher verification log",
                ExceptionFramework.PCI_DSS_V4, "PCI-Req-3.4", "POL-009", "AST-004 DB-CardVault", "RSK-005",
                "EVD-014", "CAP-021", ExceptionSeverity.HIGH, ExceptionSeverity.HIGH,
                ExceptionStatus.EXPIRED, 5, 4, "DBA / Cloud Sec", "CISO", 1, 2, 30,
                LocalDate.of(2026, 11, 28), -9,
                "Legacy NAS backup utility scheduled for KMS envelope migration.",
                "Script omits explicit AES-256 header in verification manifest.",
                "Volume-level SAN encryption active; manifest verification pending", CompensatingStatus.PARTIAL);

        seed("EXC-009", "USB Mass Storage Exception for DC Firmware",
                "Temporary USB enablement on 2 Data Center engineering laptops",
                ExceptionFramework.INTERNAL_POLICY, "ISO-A.7.10", "POL-003", "AST-031 DC-Cairo-01", "RSK-013",
                "EVD-018", "", ExceptionSeverity.LOW, ExceptionSeverity.LOW,
                ExceptionStatus.REVOKED_CLOSED, 5, 4, "Facilities & Sec", "CISO", 0, 2, 14,
                LocalDate.of(2026, 10, 15), 0,
                "Firmware flashing for air-gapped Cairo DC SAN switches.",
                "Air-gapped SAN lacked network management plane.",
                "Dedicated encrypted USB scanned offline & revoked post-maintenance", CompensatingStatus.VERIFIED);

        seed("EXC-010", "CI/CD Runner Ephemeral Image Waiver",
                "Temporary waiver for unsigned base container during registry migration",
                ExceptionFramework.INTERNAL_POLICY, "ISO-A.8.25", "POL-010", "AST-021 CI-CD-Runner-01", "RSK-011",
                "", "CAP-019", ExceptionSeverity.MEDIUM, ExceptionSeverity.LOW,
                ExceptionStatus.REVOKED_CLOSED, 5, 4, "DevOps Lead", "CISO", 0, 2, 30,
                LocalDate.of(2026, 10, 28), 0,
                "Container registry migration completed.",
                "Cosign signature pipeline required registry cutover.",
                "Isolated build runner with egress deny rules", CompensatingStatus.VERIFIED);

        seed("EXC-011", "Remote Contractor VDI Clipboard Access",
                "Temporary clipboard permission for UX design contractor",
                ExceptionFramework.INTERNAL_POLICY, "ISO-A.6.7", "POL-003", "AST-033 Design-SaaS", "RSK-016",
                "", "", ExceptionSeverity.LOW, ExceptionSeverity.LOW,
                ExceptionStatus.REVOKED_CLOSED, 5, 4, "HR & Legal", "CISO", 0, 2, 30,
                LocalDate.of(2026, 11, 5), 0,
                "Short-term Figma asset export completed.",
                "Contractor engagement concluded.",
                "Watermarked VDI session with DLP monitoring", CompensatingStatus.VERIFIED);

        seed("EXC-012", "DR-Site-Frankfurt Failover Window Deferral",
                "Rescheduled Q3 DR failover test by 2 weeks due to ISP upgrade",
                ExceptionFramework.ISO_27001, "ISO-A.5.29", "POL-007", "AST-029 DR-Site-Frankfurt", "RSK-014",
                "EVD-015", "", ExceptionSeverity.MEDIUM, ExceptionSeverity.LOW,
                ExceptionStatus.REVOKED_CLOSED, 5, 4, "IT Operations", "IT Director", 0, 2, 14,
                LocalDate.of(2026, 11, 10), 0,
                "ISP BGP circuit upgrade completed prior to failover drill.",
                "Carrier maintenance window overlapped scheduled test.",
                "Automated synthetic replication health checks hourly", CompensatingStatus.VERIFIED);
    }

    private void seed(
            String code, String title, String summary, ExceptionFramework fw, String ctrl, String pol,
            String asset, String risk, String evd, String cap, ExceptionSeverity sev, ExceptionSeverity resRisk,
            ExceptionStatus status, int lcStep, int appStep, String owner, String approver, int renUsed, int maxRen,
            int dur, LocalDate expiry, int daysRem, String just, String root, String comp, CompensatingStatus compStatus) {
        RiskException e = new RiskException();
        e.setExceptionCode(code);
        e.setTitle(title);
        e.setDeviationSummary(summary);
        e.setFramework(fw);
        e.setLinkedControl(ctrl);
        e.setLinkedPolicy(pol);
        e.setAffectedAsset(asset);
        e.setLinkedRiskId(risk);
        e.setLinkedEvidenceCode(evd);
        e.setFallbackCapCode(cap);
        e.setSeverity(sev);
        e.setResidualRisk(resRisk);
        e.setStatus(status);
        e.setLifecycleStep(lcStep);
        e.setApprovalStep(appStep);
        e.setOwner(owner);
        e.setExecutiveApprover(approver);
        e.setRenewalsUsed(renUsed);
        e.setMaxRenewals(maxRen);
        e.setRequestedDurationDays(dur);
        e.setExpiryDate(expiry);
        e.setDaysRemaining(daysRem);
        e.setBusinessJustification(just);
        e.setTechnicalRootCause(root);
        e.setCompensatingControl(comp);
        e.setCompensatingStatus(compStatus);
        repo.save(e);
    }

    // --- Helpers ---

    private RiskException findException(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Risk exception not found"));
    }

    private User loadActor(Long actorId) {
        return actorId == null ? null : users.findById(actorId).orElse(null);
    }

    private List<ExpiryAlert> buildWatchlist(List<RiskException> all) {
        List<ExpiryAlert> alerts = new ArrayList<>();
        all.stream().filter(e -> e.getStatus() == ExceptionStatus.EXPIRING_SOON && e.getRenewalsUsed() < e.getMaxRenewals())
                .findFirst()
                .ifPresent(e -> alerts.add(new ExpiryAlert(
                        "Exception Expiring", "WARNING", e.getExceptionCode(),
                        "[Exception Expiring] " + e.getExceptionCode() + " (" + e.getTitle() + ")",
                        "Expires in " + e.getDaysRemaining() + " days — Renew or open CAP task")));

        all.stream().filter(e -> e.getRenewalsUsed() >= e.getMaxRenewals() && e.getStatus() != ExceptionStatus.REVOKED_CLOSED)
                .findFirst()
                .ifPresent(e -> alerts.add(new ExpiryAlert(
                        "Renewal Cap Reached", "CRITICAL", e.getExceptionCode(),
                        "[Renewal Cap Reached] " + e.getExceptionCode() + " (" + e.getTitle() + ")",
                        e.getRenewalsUsed() + "/" + e.getMaxRenewals() + " renewals used " + e.getLinkedControl() + " requires remediation")));

        all.stream().filter(e -> e.getStatus() == ExceptionStatus.PENDING_APPROVAL)
                .findFirst()
                .ifPresent(e -> alerts.add(new ExpiryAlert(
                        "Pending CISO Sign-off", "INFO", e.getExceptionCode(),
                        "[Pending CISO Sign-off] " + e.getExceptionCode() + " (" + e.getTitle() + ")",
                        e.getSeverity().getLabel() + " risk; compensating control attached")));
        return alerts;
    }

    private ExceptionResponse toResponse(RiskException e) {
        return new ExceptionResponse(
                e.getId(),
                e.getExceptionCode(),
                e.getTitle(),
                e.getDeviationSummary(),
                e.getFramework(),
                e.getFramework().getLabel(),
                e.getLinkedControl(),
                e.getLinkedPolicy(),
                e.getAffectedAsset(),
                e.getLinkedRiskId(),
                e.getLinkedEvidenceCode(),
                e.getFallbackCapCode(),
                e.getSeverity(),
                e.getSeverity().getLabel(),
                e.getResidualRisk(),
                e.getResidualRisk().getLabel(),
                e.getStatus(),
                e.getStatus().getLabel(),
                e.getLifecycleStep(),
                e.getApprovalStep(),
                e.getOwner(),
                e.getExecutiveApprover(),
                e.getRenewalsUsed(),
                e.getMaxRenewals(),
                e.getRequestedDurationDays(),
                e.getExpiryDate(),
                e.getDaysRemaining(),
                formatCountdown(e),
                e.getBusinessJustification(),
                e.getTechnicalRootCause(),
                e.getCompensatingControl(),
                e.getCompensatingStatus(),
                e.getCompensatingStatus().getLabel(),
                e.getRemindersSent());
    }

    private ApprovalQueueCardResponse toApprovalCard(RiskException e) {
        int cur = e.getApprovalStep();
        List<ApprovalStepItem> steps = List.of(
                new ApprovalStepItem(1, "Requester", stepState(1, cur)),
                new ApprovalStepItem(2, "GRC Analyst", stepState(2, cur)),
                new ApprovalStepItem(3, "Risk Owner", stepState(3, cur)),
                new ApprovalStepItem(4, "CISO/CRO Sign-off", stepState(4, cur)));

        return new ApprovalQueueCardResponse(
                e.getId(),
                e.getExceptionCode(),
                e.getTitle(),
                e.getSeverity(),
                e.getSeverity().getLabel(),
                e.getStatus(),
                e.getStatus().getLabel(),
                e.getOwner(),
                e.getRenewalsUsed(),
                e.getMaxRenewals(),
                formatCountdown(e),
                cur,
                e.getBusinessJustification(),
                e.getRenewalsUsed() >= e.getMaxRenewals(),
                steps);
    }

    private String stepState(int step, int cur) {
        if (step < cur) return "COMPLETED";
        if (step == cur) return "ACTIVE";
        return "PENDING";
    }

    private String formatCountdown(RiskException e) {
        if (e.getStatus() == ExceptionStatus.REVOKED_CLOSED) return "Closed";
        if (e.getDaysRemaining() < 0) return "Overdue " + Math.abs(e.getDaysRemaining()) + "d";
        return e.getDaysRemaining() + " days left";
    }

    private void parseControlAndPolicy(RiskException e, String raw) {
        if (raw == null || raw.isBlank()) {
            e.setLinkedControl("");
            e.setLinkedPolicy("");
            return;
        }
        String[] parts = raw.split("[/,]");
        for (String p : parts) {
            String t = p.trim();
            if (t.toUpperCase(Locale.ROOT).startsWith("POL")) {
                e.setLinkedPolicy(t);
            } else if (!t.isEmpty()) {
                e.setLinkedControl(t);
            }
        }
    }

    private String nextExceptionCode() {
        int max = repo.findAllByOrderByExceptionCodeAsc().stream()
                .map(RiskException::getExceptionCode)
                .mapToInt(this::extractTrailingInt)
                .max()
                .orElse(0);
        return String.format("EXC-%03d", max + 1);
    }

    private String nextFallbackCapCode() {
        int max = repo.findAllByOrderByExceptionCodeAsc().stream()
                .map(RiskException::getFallbackCapCode)
                .mapToInt(this::extractTrailingInt)
                .max()
                .orElse(49);
        return String.format("CAP-%03d", max + 1);
    }

    private int extractTrailingInt(String code) {
        if (code == null) return 0;
        Matcher m = CODE_NUM_PATTERN.matcher(code);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    private boolean matchesSearch(RiskException e, String q) {
        return contains(e.getExceptionCode(), q)
                || contains(e.getTitle(), q)
                || contains(e.getOwner(), q)
                || contains(e.getAffectedAsset(), q)
                || contains(e.getLinkedControl(), q)
                || contains(e.getLinkedPolicy(), q)
                || contains(e.getLinkedRiskId(), q);
    }

    private boolean contains(String v, String q) {
        return v != null && v.toLowerCase(Locale.ROOT).contains(q);
    }

    private String blankToNone(String v) {
        return v == null || v.isBlank() ? "None" : v;
    }

    private String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }

    private int pct(long part, long total) {
        return total <= 0 ? 0 : (int) Math.round(part * 100.0 / total);
    }

    private String csv(String value) {
        if (value == null) return "";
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
