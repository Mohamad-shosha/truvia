package com.nextrisk.policy.service;

import com.nextrisk.activity.ActivityService;
import com.nextrisk.auth.entity.User;
import com.nextrisk.auth.repository.UserRepository;
import com.nextrisk.common.ApiException;
import com.nextrisk.policy.PolicyEnums.AiGapSeverity;
import com.nextrisk.policy.PolicyEnums.AiGapStatus;
import com.nextrisk.policy.PolicyEnums.CampaignStatus;
import com.nextrisk.policy.PolicyEnums.LifecycleStage;
import com.nextrisk.policy.PolicyEnums.PolicyCategory;
import com.nextrisk.policy.PolicyEnums.ReviewCadence;
import com.nextrisk.policy.PolicyEnums.VersionBumpType;
import com.nextrisk.policy.dto.PolicyDtos.AiGapCheckResponse;
import com.nextrisk.policy.dto.PolicyDtos.AiGapItemResponse;
import com.nextrisk.policy.dto.PolicyDtos.CampaignCreateRequest;
import com.nextrisk.policy.dto.PolicyDtos.CampaignResponse;
import com.nextrisk.policy.dto.PolicyDtos.DepartmentAttestation;
import com.nextrisk.policy.dto.PolicyDtos.DraftRevisionResultResponse;
import com.nextrisk.policy.dto.PolicyDtos.GovernanceAlert;
import com.nextrisk.policy.dto.PolicyDtos.PipelineBucket;
import com.nextrisk.policy.dto.PolicyDtos.PolicyCreateRequest;
import com.nextrisk.policy.dto.PolicyDtos.PolicyDetailResponse;
import com.nextrisk.policy.dto.PolicyDtos.PolicyOverviewResponse;
import com.nextrisk.policy.dto.PolicyDtos.PolicyPageResponse;
import com.nextrisk.policy.dto.PolicyDtos.PolicyRevisionResponse;
import com.nextrisk.policy.dto.PolicyDtos.PolicySummaryResponse;
import com.nextrisk.policy.dto.PolicyDtos.PolicyUpdateRequest;
import com.nextrisk.policy.dto.PolicyDtos.PublishVersionRequest;
import com.nextrisk.policy.dto.PolicyDtos.ReminderResponse;
import com.nextrisk.policy.dto.PolicyDtos.StageUpdateRequest;
import com.nextrisk.policy.dto.PolicyDtos.TraceabilityRowResponse;
import com.nextrisk.policy.dto.PolicyDtos.WorkflowActionRequest;
import com.nextrisk.policy.dto.PolicyDtos.WorkflowCardResponse;
import com.nextrisk.policy.dto.PolicyDtos.WorkflowStepItem;
import com.nextrisk.policy.entity.GovernancePolicy;
import com.nextrisk.policy.entity.PolicyAiGap;
import com.nextrisk.policy.entity.PolicyAttestationCampaign;
import com.nextrisk.policy.entity.PolicyRevision;
import com.nextrisk.policy.repository.GovernancePolicyRepository;
import com.nextrisk.policy.repository.PolicyAiGapRepository;
import com.nextrisk.policy.repository.PolicyAttestationCampaignRepository;
import com.nextrisk.policy.repository.PolicyRevisionRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PolicyLifecycleService {

    private static final Pattern VERSION_PATTERN = Pattern.compile("v?(\\d+)\\.(\\d+)");
    private static final Pattern CODE_NUM_PATTERN = Pattern.compile("(\\d+)$");
    private static final Pattern AUDIENCE_COUNT_PATTERN = Pattern.compile("\\((\\d+)\\)");

    private final GovernancePolicyRepository policies;
    private final PolicyRevisionRepository revisions;
    private final PolicyAttestationCampaignRepository campaigns;
    private final PolicyAiGapRepository aiGaps;
    private final UserRepository users;
    private final ActivityService activity;

    public PolicyLifecycleService(
            GovernancePolicyRepository policies,
            PolicyRevisionRepository revisions,
            PolicyAttestationCampaignRepository campaigns,
            PolicyAiGapRepository aiGaps,
            UserRepository users,
            ActivityService activity) {
        this.policies = policies;
        this.revisions = revisions;
        this.campaigns = campaigns;
        this.aiGaps = aiGaps;
        this.users = users;
        this.activity = activity;
    }

    @Transactional
    public PolicyOverviewResponse overview() {
        ensureSeeded();
        List<GovernancePolicy> all = policies.findAllByOrderByPolicyCodeAsc();
        long total = all.size();
        long domains = all.stream().map(GovernancePolicy::getCategory).distinct().count();
        long published = all.stream().filter(p -> p.getLifecycleStage() == LifecycleStage.PUBLISHED).count();
        long pendingApproval = all.stream()
                .filter(p -> p.getLifecycleStage() == LifecycleStage.UNDER_REVIEW
                        || p.getLifecycleStage() == LifecycleStage.AWAITING_APPROVAL)
                .count();
        long reviewDue = all.stream().filter(p -> p.getLifecycleStage() == LifecycleStage.REVIEW_DUE).count();
        long draft = all.stream().filter(p -> p.getLifecycleStage() == LifecycleStage.DRAFT).count();
        long underReview = all.stream().filter(p -> p.getLifecycleStage() == LifecycleStage.UNDER_REVIEW).count();
        long awaiting = all.stream().filter(p -> p.getLifecycleStage() == LifecycleStage.AWAITING_APPROVAL).count();
        long retired = all.stream().filter(p -> p.getLifecycleStage() == LifecycleStage.RETIRED).count();

        int avgAttestation = total == 0 ? 0
                : (int) Math.round(all.stream().mapToInt(GovernancePolicy::getAttestationRate).average().orElse(0));

        long mappedCount = all.stream()
                .filter(p -> !splitCsv(p.getIsoControls()).isEmpty() || !splitCsv(p.getPciRequirements()).isEmpty())
                .count();
        int controlCoverage = total == 0 ? 0 : (int) Math.round(mappedCount * 100.0 / total);

        List<PipelineBucket> pipeline = List.of(
                new PipelineBucket("DRAFT", "Draft", draft, pct(draft, total)),
                new PipelineBucket("UNDER_REVIEW", "Under Review", underReview, pct(underReview, total)),
                new PipelineBucket("AWAITING_APPROVAL", "Awaiting Approval", awaiting, pct(awaiting, total)),
                new PipelineBucket("PUBLISHED", "Published", published, pct(published, total)),
                new PipelineBucket("REVIEW_DUE_RETIRED", "Review Due / Retired", reviewDue + retired,
                        pct(reviewDue + retired, total)));

        List<DepartmentAttestation> departments = List.of(
                new DepartmentAttestation("Engineering", 86, 60, 70),
                new DepartmentAttestation("IT & Infrastructure", 96, 46, 48),
                new DepartmentAttestation("Finance & Operations", 94, 60, 64),
                new DepartmentAttestation("HR & Legal", 98, 27, 28),
                new DepartmentAttestation("Executive & GRC", 100, 15, 15));

        List<GovernanceAlert> alerts = buildAlerts(all);

        return new PolicyOverviewResponse(
                total,
                domains,
                published,
                pendingApproval,
                reviewDue,
                avgAttestation,
                controlCoverage,
                pipeline,
                departments,
                alerts);
    }

    @Transactional
    public PolicyPageResponse listPolicies(
            String search,
            PolicyCategory category,
            String framework,
            LifecycleStage stage,
            int page,
            int size) {
        ensureSeeded();
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));

        String q = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        String fw = framework == null ? "" : framework.trim().toUpperCase(Locale.ROOT);

        List<GovernancePolicy> filtered = policies.findAllByOrderByPolicyCodeAsc().stream()
                .filter(p -> category == null || p.getCategory() == category)
                .filter(p -> stage == null || p.getLifecycleStage() == stage)
                .filter(p -> matchesFramework(p, fw))
                .filter(p -> q.isEmpty() || matchesSearch(p, q))
                .toList();

        long totalElements = filtered.size();
        int totalPages = totalElements == 0 ? 1 : (int) Math.ceil(totalElements / (double) safeSize);
        int from = Math.min(safePage * safeSize, filtered.size());
        int to = Math.min(from + safeSize, filtered.size());

        List<PolicySummaryResponse> content = filtered.subList(from, to).stream()
                .map(this::toSummary)
                .toList();

        return new PolicyPageResponse(content, safePage, safeSize, totalElements, totalPages);
    }

    @Transactional
    public PolicyDetailResponse getPolicy(Long id) {
        ensureSeeded();
        GovernancePolicy policy = findPolicy(id);
        return toDetail(policy);
    }

    @Transactional
    public PolicyDetailResponse createPolicy(Long actorId, PolicyCreateRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        GovernancePolicy p = new GovernancePolicy();
        p.setPolicyCode(nextPolicyCode());
        p.setVersion("v1.0");
        p.setTitle(req.title().trim());
        p.setCategory(req.category());
        p.setLifecycleStage(LifecycleStage.DRAFT);
        p.setOwner(req.owner().trim());
        p.setApprover(req.approver().trim());
        p.setNextApprover(req.approver().trim());
        p.setWorkflowStep(1);
        p.setReviewerNote("Initial v1.0 draft created and queued for GRC Analyst review.");
        ReviewCadence cadence = req.reviewCadence() == null ? ReviewCadence.ANNUAL : req.reviewCadence();
        p.setReviewCadence(cadence);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        p.setEffectiveDate(today);
        p.setNextReviewDate(today.plusMonths(cadence.getMonths()));
        p.setAttestationRate(0);
        p.setHasAiGap(false);
        p.setExecutiveSummary(req.executiveSummary() == null ? "" : req.executiveSummary().trim());
        p.setKeyClauses(joinLines(req.keyClauses()));
        applyMappedControls(p, req.mappedControls());
        p.setLinkedRisks(joinCsv(req.linkedRisks()));
        p.setLinkedExceptions(joinCsv(req.linkedExceptions()));

        GovernancePolicy saved = policies.save(p);

        PolicyRevision initialRev = new PolicyRevision();
        initialRev.setPolicy(saved);
        initialRev.setVersion("v1.0");
        initialRev.setRevisionDate(today);
        initialRev.setChangelogNote("Initial enterprise policy draft created");
        initialRev.setBumpType(VersionBumpType.INITIAL);
        initialRev.setPublishedBy(actor == null ? saved.getOwner() : actor.getFullName());
        revisions.save(initialRev);

        activity.record(actor, ActivityService.POLICY_LIFECYCLE_UPDATED,
                "Drafted policy " + saved.getPolicyCode(),
                saved.getTitle() + " (" + saved.getVersion() + ")");

        return toDetail(saved);
    }

    @Transactional
    public PolicyDetailResponse updatePolicy(Long actorId, Long id, PolicyUpdateRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        GovernancePolicy p = findPolicy(id);
        p.setTitle(req.title().trim());
        p.setCategory(req.category());
        if (req.reviewCadence() != null) {
            p.setReviewCadence(req.reviewCadence());
        }
        p.setOwner(req.owner().trim());
        p.setApprover(req.approver().trim());
        if (req.mappedControls() != null) {
            applyMappedControls(p, req.mappedControls());
        }
        if (req.executiveSummary() != null) {
            p.setExecutiveSummary(req.executiveSummary().trim());
        }
        if (req.keyClauses() != null) {
            p.setKeyClauses(joinLines(req.keyClauses()));
        }
        if (req.linkedRisks() != null) {
            p.setLinkedRisks(joinCsv(req.linkedRisks()));
        }
        if (req.linkedExceptions() != null) {
            p.setLinkedExceptions(joinCsv(req.linkedExceptions()));
        }
        if (req.nextReviewDate() != null) {
            p.setNextReviewDate(req.nextReviewDate());
        }

        GovernancePolicy saved = policies.save(p);
        activity.record(actor, ActivityService.POLICY_LIFECYCLE_UPDATED,
                "Updated policy " + saved.getPolicyCode(), saved.getTitle());
        return toDetail(saved);
    }

    @Transactional
    public void deletePolicy(Long actorId, Long id) {
        ensureSeeded();
        User actor = loadActor(actorId);
        GovernancePolicy p = findPolicy(id);
        String code = p.getPolicyCode();
        String title = p.getTitle();
        policies.delete(p);
        activity.record(actor, ActivityService.POLICY_LIFECYCLE_UPDATED,
                "Deleted policy " + code, title);
    }

    @Transactional
    public PolicyDetailResponse updateStage(Long actorId, Long id, StageUpdateRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        GovernancePolicy p = findPolicy(id);
        p.setLifecycleStage(req.stage());
        syncWorkflowStepForStage(p, req.stage());
        if (req.note() != null && !req.note().isBlank()) {
            p.setReviewerNote(req.note().trim());
        }
        if (req.stage() == LifecycleStage.PUBLISHED) {
            LocalDate today = LocalDate.now(ZoneOffset.UTC);
            p.setEffectiveDate(today);
            p.setNextReviewDate(today.plusMonths(p.getReviewCadence().getMonths()));
        }
        GovernancePolicy saved = policies.save(p);
        activity.record(actor, ActivityService.POLICY_LIFECYCLE_UPDATED,
                "Moved " + saved.getPolicyCode() + " to " + req.stage().getLabel(),
                saved.getTitle());
        return toDetail(saved);
    }

    @Transactional
    public PolicyDetailResponse publishVersion(Long actorId, Long id, PublishVersionRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        GovernancePolicy p = findPolicy(id);
        String nextVer = bumpVersion(p.getVersion(), req.bumpType());
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        p.setVersion(nextVer);
        p.setEffectiveDate(today);
        p.setNextReviewDate(today.plusMonths(p.getReviewCadence().getMonths()));
        GovernancePolicy saved = policies.save(p);

        PolicyRevision rev = new PolicyRevision();
        rev.setPolicy(saved);
        rev.setVersion(nextVer);
        rev.setRevisionDate(today);
        rev.setChangelogNote(req.changelogNote().trim());
        rev.setBumpType(req.bumpType());
        rev.setPublishedBy(actor == null ? saved.getOwner() : actor.getFullName());
        revisions.save(rev);

        activity.record(actor, ActivityService.POLICY_LIFECYCLE_UPDATED,
                "Published " + saved.getPolicyCode() + " " + nextVer,
                req.changelogNote().trim());
        return toDetail(saved);
    }

    @Transactional
    public PolicyDetailResponse approveAndPublish(Long actorId, Long id) {
        ensureSeeded();
        User actor = loadActor(actorId);
        GovernancePolicy p = findPolicy(id);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        p.setLifecycleStage(LifecycleStage.PUBLISHED);
        p.setWorkflowStep(4);
        p.setEffectiveDate(today);
        p.setNextReviewDate(today.plusMonths(p.getReviewCadence().getMonths()));
        p.setLastAuditSignoffDate(today);
        p.setReviewerNote("Approved and published by " + (actor == null ? p.getApprover() : actor.getFullName()));
        GovernancePolicy saved = policies.save(p);

        activity.record(actor, ActivityService.POLICY_LIFECYCLE_UPDATED,
                "Approved & published " + saved.getPolicyCode(),
                saved.getTitle() + " (" + saved.getVersion() + ")");
        return toDetail(saved);
    }

    @Transactional
    public String generatePolicyBriefMarkdown(Long id) {
        ensureSeeded();
        GovernancePolicy p = findPolicy(id);
        List<PolicyRevision> revs = revisions.findByPolicyIdOrderByRevisionDateDescIdDesc(p.getId());
        StringBuilder md = new StringBuilder();
        md.append("# ").append(p.getPolicyCode()).append(" — ").append(p.getTitle()).append("\n\n");
        md.append("- **Version:** ").append(p.getVersion()).append("\n");
        md.append("- **Lifecycle Stage:** ").append(p.getLifecycleStage().getLabel()).append("\n");
        md.append("- **Category:** ").append(p.getCategory().getLabel()).append("\n");
        md.append("- **Owner:** ").append(p.getOwner()).append("\n");
        md.append("- **Approver:** ").append(p.getApprover()).append("\n");
        md.append("- **Effective Date:** ").append(p.getEffectiveDate()).append("\n");
        md.append("- **Next Review Date:** ").append(p.getNextReviewDate()).append("\n");
        md.append("- **Review Cadence:** ").append(p.getReviewCadence().getLabel())
                .append(" (Attestation: ").append(p.getAttestationRate()).append("%)\n\n");

        md.append("## Executive Summary\n\n")
                .append(p.getExecutiveSummary() == null ? "N/A" : p.getExecutiveSummary()).append("\n\n");

        List<String> clauses = splitLines(p.getKeyClauses());
        if (!clauses.isEmpty()) {
            md.append("## Key Clauses\n\n");
            for (String c : clauses) {
                md.append("- ").append(c).append("\n");
            }
            md.append("\n");
        }

        md.append("## Linked GRC Entities\n\n");
        md.append("- **ISO 27001:2022 Controls:** ").append(String.join(", ", splitCsv(p.getIsoControls()))).append("\n");
        md.append("- **PCI-DSS v4.0 Requirements:** ").append(String.join(", ", splitCsv(p.getPciRequirements()))).append("\n");
        List<String> risks = splitCsv(p.getLinkedRisks());
        List<String> exceptions = splitCsv(p.getLinkedExceptions());
        md.append("- **Linked Risks:** ").append(risks.isEmpty() ? "None" : String.join(", ", risks)).append("\n");
        md.append("- **Linked Exceptions:** ").append(exceptions.isEmpty() ? "None" : String.join(", ", exceptions)).append("\n\n");

        md.append("## Version History\n\n");
        for (PolicyRevision r : revs) {
            md.append("- **").append(r.getVersion()).append("** (").append(r.getRevisionDate()).append(") — ")
                    .append(r.getChangelogNote()).append("\n");
        }
        return md.toString();
    }

    @Transactional
    public ReminderResponse triggerPolicyAttestationReminder(Long actorId, Long id) {
        ensureSeeded();
        User actor = loadActor(actorId);
        GovernancePolicy p = findPolicy(id);
        Instant now = Instant.now();
        List<PolicyAttestationCampaign> linked = campaigns.findByPolicyIdOrderByCampaignCodeAsc(p.getId());
        int totalReminders = 0;
        for (PolicyAttestationCampaign c : linked) {
            c.setRemindersSent(c.getRemindersSent() + 1);
            c.setLastReminderAt(now);
            campaigns.save(c);
            totalReminders += c.getRemindersSent();
        }
        if (totalReminders == 0) {
            totalReminders = 1;
        }
        activity.record(actor, ActivityService.POLICY_CAMPAIGN_UPDATED,
                "Triggered attestation reminder for " + p.getPolicyCode(),
                p.getTitle());
        return new ReminderResponse(
                p.getPolicyCode(),
                totalReminders,
                now,
                "Attestation reminder dispatched for " + p.getPolicyCode() + " (" + p.getTitle() + ")");
    }

    @Transactional
    public List<WorkflowCardResponse> listWorkflows() {
        ensureSeeded();
        return policies.findAllByOrderByPolicyCodeAsc().stream()
                .filter(p -> p.getLifecycleStage() != LifecycleStage.PUBLISHED
                        && p.getLifecycleStage() != LifecycleStage.RETIRED)
                .map(this::toWorkflowCard)
                .toList();
    }

    @Transactional
    public WorkflowCardResponse advanceWorkflow(Long actorId, Long id, WorkflowActionRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        GovernancePolicy p = findPolicy(id);
        int nextStep = Math.min(4, p.getWorkflowStep() + 1);
        p.setWorkflowStep(nextStep);

        if (nextStep == 2) {
            p.setLifecycleStage(LifecycleStage.UNDER_REVIEW);
            p.setNextApprover("GRC Analyst");
        } else if (nextStep == 3) {
            p.setLifecycleStage(LifecycleStage.AWAITING_APPROVAL);
            p.setNextApprover("IT Director");
        } else {
            p.setLifecycleStage(LifecycleStage.PUBLISHED);
            p.setNextApprover(p.getApprover());
            LocalDate today = LocalDate.now(ZoneOffset.UTC);
            p.setEffectiveDate(today);
            p.setNextReviewDate(today.plusMonths(p.getReviewCadence().getMonths()));
            p.setLastAuditSignoffDate(today);
        }

        if (req != null && req.note() != null && !req.note().isBlank()) {
            p.setReviewerNote(req.note().trim());
        } else {
            p.setReviewerNote("Advanced to stage " + nextStep + " (" + p.getLifecycleStage().getLabel() + ")");
        }

        GovernancePolicy saved = policies.save(p);
        activity.record(actor, ActivityService.POLICY_LIFECYCLE_UPDATED,
                "Approved & advanced " + saved.getPolicyCode(),
                "Moved to " + saved.getLifecycleStage().getLabel());
        return toWorkflowCard(saved);
    }

    @Transactional
    public WorkflowCardResponse requestRevisions(Long actorId, Long id, WorkflowActionRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        GovernancePolicy p = findPolicy(id);
        p.setLifecycleStage(LifecycleStage.DRAFT);
        p.setWorkflowStep(1);
        p.setNextApprover(p.getOwner());
        p.setReviewerNote(req != null && req.note() != null && !req.note().isBlank()
                ? req.note().trim()
                : "Revisions requested — returned to policy author for updates.");
        GovernancePolicy saved = policies.save(p);
        activity.record(actor, ActivityService.POLICY_LIFECYCLE_UPDATED,
                "Requested revisions for " + saved.getPolicyCode(),
                saved.getReviewerNote());
        return toWorkflowCard(saved);
    }

    @Transactional
    public List<CampaignResponse> listCampaigns() {
        ensureSeeded();
        return campaigns.findAllByOrderByCampaignCodeAsc().stream()
                .map(this::toCampaignResponse)
                .toList();
    }

    @Transactional
    public CampaignResponse createCampaign(Long actorId, CampaignCreateRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        GovernancePolicy policy = findPolicy(req.policyId());
        PolicyAttestationCampaign c = new PolicyAttestationCampaign();
        c.setCampaignCode(nextCampaignCode());
        c.setPolicy(policy);
        c.setTitle(req.title().trim());
        c.setTargetAudience(cleanAudienceLabel(req.targetAudience()));
        c.setAudienceTotal(resolveAudienceTotal(req.targetAudience(), req.audienceTotal()));
        c.setCompletedCount(0);
        c.setDueDate(req.dueDate());
        c.setStatus(CampaignStatus.ACTIVE);
        c.setRemindersSent(0);

        PolicyAttestationCampaign saved = campaigns.save(c);
        activity.record(actor, ActivityService.POLICY_CAMPAIGN_UPDATED,
                "Launched attestation campaign " + saved.getCampaignCode(),
                saved.getTitle() + " (" + policy.getPolicyCode() + ")");
        return toCampaignResponse(saved);
    }

    @Transactional
    public ReminderResponse sendCampaignReminder(Long actorId, Long id) {
        ensureSeeded();
        User actor = loadActor(actorId);
        PolicyAttestationCampaign c = campaigns.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Attestation campaign not found"));
        Instant now = Instant.now();
        c.setRemindersSent(c.getRemindersSent() + 1);
        c.setLastReminderAt(now);
        PolicyAttestationCampaign saved = campaigns.save(c);

        activity.record(actor, ActivityService.POLICY_CAMPAIGN_UPDATED,
                "Sent reminder for " + saved.getCampaignCode(),
                saved.getTitle());
        int pending = Math.max(0, saved.getAudienceTotal() - saved.getCompletedCount());
        return new ReminderResponse(
                saved.getCampaignCode(),
                saved.getRemindersSent(),
                now,
                "Reminder sent to " + pending + " pending employees for " + saved.getCampaignCode());
    }

    @Transactional
    public List<TraceabilityRowResponse> listTraceability() {
        ensureSeeded();
        return policies.findAllByOrderByPolicyCodeAsc().stream()
                .map(p -> new TraceabilityRowResponse(
                        p.getId(),
                        p.getPolicyCode(),
                        p.getTitle(),
                        splitCsv(p.getIsoControls()),
                        splitCsv(p.getPciRequirements()),
                        splitCsv(p.getLinkedRisks()),
                        splitCsv(p.getLinkedExceptions()),
                        p.getVersion(),
                        p.getLastAuditSignoffDate()))
                .toList();
    }

    @Transactional
    public AiGapCheckResponse aiGapCheck() {
        ensureSeeded();
        List<PolicyAiGap> all = aiGaps.findAllByOrderByGapCodeAsc();
        long openCount = all.stream().filter(g -> g.getStatus() == AiGapStatus.OPEN).count();
        List<AiGapItemResponse> items = all.stream().map(this::toGapResponse).toList();
        return new AiGapCheckResponse(
                "AI Policy Gap Check (ISO 27001:2022 & PCI-DSS v4.0)",
                openCount,
                all.size(),
                items);
    }

    @Transactional
    public DraftRevisionResultResponse createDraftRevisionFromGap(Long actorId, Long gapId) {
        ensureSeeded();
        User actor = loadActor(actorId);
        PolicyAiGap gap = aiGaps.findById(gapId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Policy AI gap not found"));

        GovernancePolicy p = gap.getPolicy();
        String nextVer = bumpVersion(p.getVersion(), VersionBumpType.MINOR);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        p.setVersion(nextVer);
        p.setLifecycleStage(LifecycleStage.DRAFT);
        p.setWorkflowStep(1);
        p.setReviewerNote("AI Gap Remediation (" + gap.getControlRef() + "): " + gap.getDescription());
        gap.setStatus(AiGapStatus.DRAFT_CREATED);
        aiGaps.save(gap);

        long remainingOpen = aiGaps.countByPolicyIdAndStatus(p.getId(), AiGapStatus.OPEN);
        p.setHasAiGap(remainingOpen > 0);
        GovernancePolicy savedPolicy = policies.save(p);

        PolicyRevision rev = new PolicyRevision();
        rev.setPolicy(savedPolicy);
        rev.setVersion(nextVer);
        rev.setRevisionDate(today);
        rev.setChangelogNote("Draft revision addressing " + gap.getControlRef() + " — " + gap.getDescription());
        rev.setBumpType(VersionBumpType.MINOR);
        rev.setPublishedBy(actor == null ? "AI Policy Advisor" : actor.getFullName());
        revisions.save(rev);

        activity.record(actor, ActivityService.POLICY_LIFECYCLE_UPDATED,
                "Created AI gap draft revision for " + savedPolicy.getPolicyCode(),
                gap.getControlRef() + " -> " + nextVer);

        return new DraftRevisionResultResponse(
                toGapResponse(gap),
                toDetail(savedPolicy),
                "Created draft revision " + nextVer + " for " + savedPolicy.getPolicyCode() + " addressing " + gap.getControlRef());
    }

    @Transactional
    public String exportCsv() {
        ensureSeeded();
        StringBuilder sb = new StringBuilder();
        sb.append("Policy Code,Version,Title,Category,Lifecycle Stage,Owner,Approver,ISO Controls,PCI Requirements,Attestation %,Next Review\n");
        for (GovernancePolicy p : policies.findAllByOrderByPolicyCodeAsc()) {
            sb.append(csv(p.getPolicyCode())).append(',')
                    .append(csv(p.getVersion())).append(',')
                    .append(csv(p.getTitle())).append(',')
                    .append(csv(p.getCategory().getLabel())).append(',')
                    .append(csv(p.getLifecycleStage().getLabel())).append(',')
                    .append(csv(p.getOwner())).append(',')
                    .append(csv(p.getApprover())).append(',')
                    .append(csv(String.join("; ", splitCsv(p.getIsoControls())))).append(',')
                    .append(csv(String.join("; ", splitCsv(p.getPciRequirements())))).append(',')
                    .append(p.getAttestationRate()).append("%,")
                    .append(p.getNextReviewDate() == null ? "" : p.getNextReviewDate()).append('\n');
        }
        return sb.toString();
    }

    // --- Seed data matching the 9 TRUVIA Policy Lifecycle screens ---

    private void ensureSeeded() {
        if (policies.count() > 0) {
            return;
        }
        GovernancePolicy p1 = seedPolicy("POL-001", "v3.2", "Information Security Policy (ISP)",
                PolicyCategory.GOVERNANCE, LifecycleStage.PUBLISHED, "CISO", "Executive Board", "Executive Board", 4,
                "Board-approved ISMS baseline policy.", ReviewCadence.ANNUAL,
                LocalDate.of(2026, 1, 15), LocalDate.of(2027, 1, 15), LocalDate.of(2026, 10, 15),
                98, false,
                "Establishes the overarching information security management system (ISMS) governance framework, executive accountability, and mandatory security principles for all personnel and third parties.",
                "Clause 1: Executive governance & CISO authority\nClause 2: Risk-based security controls\nClause 3: Annual review & statutory compliance",
                "ISO-A.5.1", "PCI-Req-12.1", "RSK-002", "");

        GovernancePolicy p2 = seedPolicy("POL-002", "v2.4", "Access Control & IAM Policy",
                PolicyCategory.IDENTITY_ACCESS, LifecycleStage.REVIEW_DUE, "IAM Architect", "CISO", "CISO", 2,
                "Annual review due in 12 days — assign reviewer to validate JIT PAM clauses.", ReviewCadence.ANNUAL,
                LocalDate.of(2025, 12, 15), LocalDate.of(2026, 12, 15), LocalDate.of(2026, 6, 12),
                93, true,
                "Defines least-privilege access, role-based access control (RBAC), privileged access management (PAM), and multi-factor authentication requirements across enterprise assets.",
                "Clause 1: Least privilege & need-to-know\nClause 2: MFA for all remote & privileged sessions\nClause 3: Quarterly access recertification",
                "ISO-A.5.15,ISO-A.8.2", "PCI-Req-7.1", "RSK-007", "");

        GovernancePolicy p3 = seedPolicy("POL-003", "v2.1", "Acceptable Use Policy (AUP)",
                PolicyCategory.GOVERNANCE, LifecycleStage.PUBLISHED, "HR & Legal", "CISO", "CISO", 4,
                "Published and attested across enterprise workforce.", ReviewCadence.ANNUAL,
                LocalDate.of(2026, 2, 1), LocalDate.of(2027, 2, 1), LocalDate.of(2026, 10, 18),
                97, false,
                "Sets mandatory rules for acceptable use of corporate devices, cloud services, generative AI tools, and sensitive enterprise data.",
                "Clause 1: Approved software & SaaS usage\nClause 2: Prohibited data exfiltration\nClause 3: Annual employee attestation",
                "ISO-A.5.10", "PCI-Req-12.3", "", "");

        GovernancePolicy p4 = seedPolicy("POL-004", "v1.5", "Patch Management Procedure",
                PolicyCategory.TECHNICAL_OPERATIONS, LifecycleStage.AWAITING_APPROVAL, "SecOps Manager", "IT Director", "IT Director", 3,
                "GRC analyst approved CISA KEV 48-hour SLA update. Awaiting IT director final sign-off.", ReviewCadence.SEMI_ANNUAL,
                LocalDate.of(2026, 6, 10), LocalDate.of(2026, 12, 10), LocalDate.of(2026, 8, 22),
                82, true,
                "Establishes vulnerability remediation SLAs, emergency CISA KEV patching windows, and automated deployment verification across production and CDE systems.",
                "Clause 1: 48-hour SLA for actively exploited KEVs\nClause 2: 14-day SLA for Critical CVEs\nClause 3: Automated rollback & verification",
                "ISO-A.8.8", "PCI-Req-6.3", "RSK-004,RSK-008", "");

        GovernancePolicy p5 = seedPolicy("POL-005", "v2.0", "Data Classification & Handling Policy",
                PolicyCategory.DATA_CRYPTO, LifecycleStage.PUBLISHED, "Data Privacy Officer", "CISO", "CISO", 4,
                "Aligned with PCI-DSS v4.0 PAN protection controls.", ReviewCadence.ANNUAL,
                LocalDate.of(2026, 3, 10), LocalDate.of(2027, 3, 10), LocalDate.of(2026, 9, 30),
                91, false,
                "Defines four data classification tiers (Public, Internal, Confidential, Restricted/PAN) and mandatory labeling, storage, and retention controls.",
                "Clause 1: Data classification taxonomy\nClause 2: Restricted & PAN encryption rules\nClause 3: Secure disposal & retention",
                "ISO-A.5.12,ISO-A.5.13", "PCI-Req-3.1", "RSK-005", "");

        GovernancePolicy p6 = seedPolicy("POL-006", "v1.8", "Third-Party Vendor Security Policy",
                PolicyCategory.GOVERNANCE, LifecycleStage.PUBLISHED, "GRC Manager", "CISO", "CISO", 4,
                "Includes SOC 2 Type II and PCI AoC annual verification.", ReviewCadence.ANNUAL,
                LocalDate.of(2026, 4, 1), LocalDate.of(2027, 4, 1), LocalDate.of(2026, 10, 5),
                89, false,
                "Governs third-party risk assessments, contractual security addenda, subprocessor oversight, and continuous vendor monitoring.",
                "Clause 1: Pre-onboarding security due diligence\nClause 2: Tier-1 vendor annual audit rights\nClause 3: Incident notification SLA (24h)",
                "ISO-A.5.19,ISO-A.5.21", "PCI-Req-12.8", "RSK-018", "EXC-001");

        GovernancePolicy p7 = seedPolicy("POL-007", "v2.3", "Backup & Disaster Recovery Policy",
                PolicyCategory.RESILIENCE_PHYSICAL, LifecycleStage.PUBLISHED, "IT Operations", "IT Director", "IT Director", 4,
                "Immutable offsite backups verified in Q3 DR test.", ReviewCadence.ANNUAL,
                LocalDate.of(2026, 6, 1), LocalDate.of(2027, 6, 1), LocalDate.of(2026, 11, 1),
                95, false,
                "Specifies RPO/RTO targets, immutable backup schedules, encrypted replication, and semi-annual disaster recovery failover testing.",
                "Clause 1: Tier-1 RPO <= 15m, RTO <= 2h\nClause 2: Immutable air-gapped backups\nClause 3: Semi-annual restore drills",
                "ISO-A.8.13,ISO-A.5.30", "PCI-Req-12.10", "RSK-014", "");

        GovernancePolicy p8 = seedPolicy("POL-008", "v1.4", "Vulnerability Management Standard",
                PolicyCategory.TECHNICAL_OPERATIONS, LifecycleStage.UNDER_REVIEW, "SecOps Manager", "CISO", "CISO", 2,
                "GRC analyst reviewing EPSS > 70% composite prioritization formula.", ReviewCadence.ANNUAL,
                LocalDate.of(2026, 1, 20), LocalDate.of(2027, 1, 20), LocalDate.of(2026, 9, 10),
                84, false,
                "Defines continuous authenticated scanning, external ASV scans, EPSS/CVSS risk prioritization, and exception governance.",
                "Clause 1: Weekly authenticated scans\nClause 2: Quarterly PCI ASV scans\nClause 3: EPSS + business criticality scoring",
                "ISO-A.8.8", "PCI-Req-11.3", "RSK-004", "");

        GovernancePolicy p9 = seedPolicy("POL-009", "v1.9", "Cryptographic & Key Management Policy",
                PolicyCategory.DATA_CRYPTO, LifecycleStage.PUBLISHED, "Cloud Security", "CISO", "CISO", 4,
                "AI Gap Check flagged PCI-DSS v4.0 Req 3.5.1 key rotation documentation.", ReviewCadence.ANNUAL,
                LocalDate.of(2026, 2, 15), LocalDate.of(2027, 2, 15), LocalDate.of(2026, 10, 20),
                92, true,
                "Establishes approved cryptographic algorithms (AES-256-GCM, TLS 1.3), HSM/KMS key lifecycle management, and split-knowledge controls.",
                "Clause 1: Approved cipher suites & TLS 1.3\nClause 2: HSM/KMS key custody & rotation\nClause 3: Zero hardcoded secrets policy",
                "ISO-A.8.24", "PCI-Req-3.5", "RSK-005", "");

        GovernancePolicy p10 = seedPolicy("POL-010", "v2.2", "Secure SDLC & Change Management Policy",
                PolicyCategory.TECHNICAL_OPERATIONS, LifecycleStage.PUBLISHED, "AppSec Lead", "CISO", "CISO", 4,
                "Enforces SAST, SCA, peer review, and separation of duties in CI/CD.", ReviewCadence.ANNUAL,
                LocalDate.of(2026, 3, 1), LocalDate.of(2027, 3, 1), LocalDate.of(2026, 11, 12),
                88, false,
                "Mandates threat modeling, peer code review, automated SAST/DAST/SCA gates, and change approval boards for production deployments.",
                "Clause 1: Mandatory PR review & CI security gates\nClause 2: Separation of dev & prod access\nClause 3: Annual secure coding training",
                "ISO-A.8.25,ISO-A.8.32", "PCI-Req-6.2", "RSK-001", "");

        GovernancePolicy p11 = seedPolicy("POL-011", "v2.0", "Incident Response & Escalation Plan",
                PolicyCategory.RESILIENCE_PHYSICAL, LifecycleStage.PUBLISHED, "SOC Manager", "CISO", "CISO", 4,
                "Engineering attestation campaign active (74% complete).", ReviewCadence.ANNUAL,
                LocalDate.of(2026, 1, 10), LocalDate.of(2027, 1, 10), LocalDate.of(2026, 10, 1),
                74, true,
                "Defines severity triage, 24/7 incident command, regulatory breach notification timelines, and post-incident root cause analysis.",
                "Clause 1: P1 containment within 1 hour\nClause 2: 72-hour regulatory breach notification\nClause 3: Mandatory blameless postmortems",
                "ISO-A.5.24,ISO-A.5.26", "PCI-Req-12.10", "RSK-009", "");

        GovernancePolicy p12 = seedPolicy("POL-012", "v1.2", "Physical & Environmental Security Policy",
                PolicyCategory.RESILIENCE_PHYSICAL, LifecycleStage.DRAFT, "Facilities & Sec", "IT Director", "IT Director", 1,
                "Drafting updated biometric access & 90-day CCTV retention clauses for Cairo & Frankfurt DCs.", ReviewCadence.ANNUAL,
                LocalDate.of(2026, 5, 1), LocalDate.of(2027, 5, 1), LocalDate.of(2026, 4, 15),
                85, false,
                "Governs physical perimeter access, visitor escort logs, biometric authentication, and 90-day CCTV retention for data centers and offices.",
                "Clause 1: Biometric access for server rooms\nClause 2: 90-day CCTV retention & audit\nClause 3: Environmental fire & HVAC controls",
                "ISO-A.7.1,ISO-A.7.4", "PCI-Req-9.1", "RSK-012", "");

        // Revisions
        seedRevision(p1, "v3.2", LocalDate.of(2026, 1, 15), "Aligned with ISO/IEC 27001:2022", VersionBumpType.MINOR, "CISO");
        seedRevision(p1, "v3.1", LocalDate.of(2025, 1, 10), "Added cloud governance scope", VersionBumpType.MINOR, "CISO");
        seedRevision(p2, "v2.4", LocalDate.of(2025, 12, 15), "Added PAM session recording mandate", VersionBumpType.MINOR, "IAM Architect");
        seedRevision(p3, "v2.1", LocalDate.of(2026, 2, 1), "Added enterprise AI usage guidelines", VersionBumpType.MINOR, "HR & Legal");
        seedRevision(p4, "v1.5", LocalDate.of(2026, 6, 10), "Added CISA KEV 48-hour emergency patching SLA", VersionBumpType.MINOR, "SecOps Manager");
        seedRevision(p5, "v2.0", LocalDate.of(2026, 3, 10), "Major PCI-DSS v4.0 PAN classification update", VersionBumpType.MAJOR, "Data Privacy Officer");
        seedRevision(p6, "v1.8", LocalDate.of(2026, 4, 1), "Updated subprocessor notification clauses", VersionBumpType.MINOR, "GRC Manager");
        seedRevision(p7, "v2.3", LocalDate.of(2026, 6, 1), "Added immutable backup verification cadence", VersionBumpType.MINOR, "IT Operations");
        seedRevision(p8, "v1.4", LocalDate.of(2026, 1, 20), "Introduced EPSS > 70% prioritization threshold", VersionBumpType.MINOR, "SecOps Manager");
        seedRevision(p9, "v1.9", LocalDate.of(2026, 2, 15), "Enforced TLS 1.3 and deprecated TLS 1.2 weak ciphers", VersionBumpType.MINOR, "Cloud Security");
        seedRevision(p10, "v2.2", LocalDate.of(2026, 3, 1), "Added SBOM and container signing gate", VersionBumpType.MINOR, "AppSec Lead");
        seedRevision(p11, "v2.0", LocalDate.of(2026, 1, 10), "Aligned breach playbooks with PCI-DSS v4.0", VersionBumpType.MAJOR, "SOC Manager");
        seedRevision(p12, "v1.2", LocalDate.of(2026, 5, 1), "Drafting Cairo & Frankfurt DC biometric clauses", VersionBumpType.MINOR, "Facilities & Sec");

        // Attestation Campaigns
        seedCampaign("CMP-01", p1, "2026 Annual InfoSec & AUP Sign-Off", "All Employees", 320, 312, LocalDate.of(2026, 12, 20), CampaignStatus.ACTIVE);
        seedCampaign("CMP-02", p11, "Incident Response & Escalation Attestation", "Engineering & DevOps", 70, 52, LocalDate.of(2026, 12, 10), CampaignStatus.ACTION_NEEDED);
        seedCampaign("CMP-03", p10, "PCI-DSS Secure SDLC Developer Attestation", "Engineering & DevOps", 95, 84, LocalDate.of(2026, 12, 28), CampaignStatus.ACTIVE);
        seedCampaign("CMP-04", p5, "Data Classification & PAN Handling Sign-Off", "Finance & Operations", 64, 59, LocalDate.of(2026, 12, 18), CampaignStatus.ACTIVE);

        // AI Policy Alignment Gaps
        seedGap("GAP-001", p9, "PCI-DSS v4.0", "PCI-Req-3.5.1",
                "Missing PCI-DSS v4.0 Req 3.5.1 automated key rotation & cryptographic architecture documentation clause.",
                AiGapSeverity.HIGH);
        seedGap("GAP-002", p4, "ISO 27001:2022", "ISO-A.8.8",
                "Does not explicitly reference ISO 27001:2022 A.8.8 threat intelligence feed correlation (CISA KEV).",
                AiGapSeverity.HIGH);
        seedGap("GAP-003", p2, "PCI-DSS v4.0", "PCI-Req-8.4.2",
                "Requires PCI-DSS v4.0 Req 8.4.2 MFA enforcement wording for all non-console administrative access.",
                AiGapSeverity.CRITICAL);
        seedGap("GAP-004", p11, "PCI-DSS v4.0", "PCI-Req-12.10.5",
                "Add explicit PCI-DSS v4.0 Req 12.10.5 alert response procedure for unauthorized payment page script changes.",
                AiGapSeverity.HIGH);
    }

    private GovernancePolicy seedPolicy(
            String code, String version, String title, PolicyCategory category, LifecycleStage stage,
            String owner, String approver, String nextApprover, int workflowStep, String reviewerNote,
            ReviewCadence cadence, LocalDate effective, LocalDate nextReview, LocalDate lastAudit,
            int attestationRate, boolean hasAiGap, String summary, String clauses,
            String iso, String pci, String risks, String exceptions) {
        GovernancePolicy p = new GovernancePolicy();
        p.setPolicyCode(code);
        p.setVersion(version);
        p.setTitle(title);
        p.setCategory(category);
        p.setLifecycleStage(stage);
        p.setOwner(owner);
        p.setApprover(approver);
        p.setNextApprover(nextApprover);
        p.setWorkflowStep(workflowStep);
        p.setReviewerNote(reviewerNote);
        p.setReviewCadence(cadence);
        p.setEffectiveDate(effective);
        p.setNextReviewDate(nextReview);
        p.setLastAuditSignoffDate(lastAudit);
        p.setAttestationRate(attestationRate);
        p.setHasAiGap(hasAiGap);
        p.setExecutiveSummary(summary);
        p.setKeyClauses(clauses);
        p.setIsoControls(iso);
        p.setPciRequirements(pci);
        p.setLinkedRisks(risks);
        p.setLinkedExceptions(exceptions);
        return policies.save(p);
    }

    private void seedRevision(GovernancePolicy p, String ver, LocalDate date, String note, VersionBumpType bump, String by) {
        PolicyRevision r = new PolicyRevision();
        r.setPolicy(p);
        r.setVersion(ver);
        r.setRevisionDate(date);
        r.setChangelogNote(note);
        r.setBumpType(bump);
        r.setPublishedBy(by);
        revisions.save(r);
    }

    private void seedCampaign(String code, GovernancePolicy p, String title, String audience, int total, int completed, LocalDate due, CampaignStatus status) {
        PolicyAttestationCampaign c = new PolicyAttestationCampaign();
        c.setCampaignCode(code);
        c.setPolicy(p);
        c.setTitle(title);
        c.setTargetAudience(audience);
        c.setAudienceTotal(total);
        c.setCompletedCount(completed);
        c.setDueDate(due);
        c.setStatus(status);
        c.setRemindersSent(0);
        campaigns.save(c);
    }

    private void seedGap(String code, GovernancePolicy p, String fw, String ctrl, String desc, AiGapSeverity sev) {
        PolicyAiGap g = new PolicyAiGap();
        g.setGapCode(code);
        g.setPolicy(p);
        g.setFramework(fw);
        g.setControlRef(ctrl);
        g.setDescription(desc);
        g.setSeverity(sev);
        g.setStatus(AiGapStatus.OPEN);
        aiGaps.save(g);
    }

    // --- Helpers ---

    private GovernancePolicy findPolicy(Long id) {
        return policies.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Policy not found"));
    }

    private User loadActor(Long actorId) {
        return actorId == null ? null : users.findById(actorId).orElse(null);
    }

    private List<GovernanceAlert> buildAlerts(List<GovernancePolicy> all) {
        List<GovernanceAlert> alerts = new ArrayList<>();
        all.stream()
                .filter(p -> p.getLifecycleStage() == LifecycleStage.AWAITING_APPROVAL)
                .findFirst()
                .ifPresent(p -> alerts.add(new GovernanceAlert(
                        "Policy Workflow", "WARNING", p.getPolicyCode(),
                        "[Policy Workflow] " + p.getPolicyCode() + " " + p.getTitle(),
                        "Status: Under Review -> Awaiting " + p.getApprover() + " Approval")));

        all.stream()
                .filter(p -> p.getLifecycleStage() == LifecycleStage.REVIEW_DUE)
                .findFirst()
                .ifPresent(p -> alerts.add(new GovernanceAlert(
                        "Review Expiring", "CRITICAL", p.getPolicyCode(),
                        "[Review Expiring] " + p.getPolicyCode() + " " + p.getTitle(),
                        "Annual review due soon (" + p.getNextReviewDate() + ") — Assign reviewer")));

        campaigns.findAllByOrderByCampaignCodeAsc().stream()
                .filter(c -> c.getStatus() == CampaignStatus.ACTION_NEEDED)
                .findFirst()
                .ifPresent(c -> {
                    int pending = Math.max(0, c.getAudienceTotal() - c.getCompletedCount());
                    int rate = pct(c.getCompletedCount(), c.getAudienceTotal());
                    alerts.add(new GovernanceAlert(
                            "Attestation Alert", "INFO", c.getPolicy().getPolicyCode(),
                            "[Attestation Alert] " + c.getPolicy().getPolicyCode() + " " + c.getPolicy().getTitle(),
                            rate + "% sign-off in " + c.getTargetAudience() + " (" + pending + " overdue employees)"));
                });
        return alerts;
    }

    private PolicySummaryResponse toSummary(GovernancePolicy p) {
        return new PolicySummaryResponse(
                p.getId(),
                p.getPolicyCode(),
                p.getVersion(),
                p.getTitle(),
                p.getCategory(),
                p.getCategory().getLabel(),
                p.getLifecycleStage(),
                p.getLifecycleStage().getLabel(),
                p.getOwner(),
                p.getApprover(),
                p.isHasAiGap(),
                splitCsv(p.getIsoControls()),
                splitCsv(p.getPciRequirements()),
                p.getAttestationRate(),
                p.getNextReviewDate(),
                p.getEffectiveDate(),
                p.getReviewCadence(),
                p.getReviewCadence().getLabel());
    }

    private PolicyDetailResponse toDetail(GovernancePolicy p) {
        List<PolicyRevisionResponse> revList = revisions.findByPolicyIdOrderByRevisionDateDescIdDesc(p.getId()).stream()
                .map(r -> new PolicyRevisionResponse(
                        r.getId(), r.getVersion(), r.getRevisionDate(),
                        r.getChangelogNote(), r.getBumpType(), r.getPublishedBy()))
                .toList();

        return new PolicyDetailResponse(
                p.getId(),
                p.getPolicyCode(),
                p.getVersion(),
                p.getTitle(),
                p.getCategory(),
                p.getCategory().getLabel(),
                p.getLifecycleStage(),
                p.getLifecycleStage().getLabel(),
                p.getLifecycleStage().getStepOrder(),
                p.getOwner(),
                p.getApprover(),
                p.getNextApprover(),
                p.getWorkflowStep(),
                p.getReviewerNote(),
                p.getReviewCadence(),
                p.getReviewCadence().getLabel(),
                p.getEffectiveDate(),
                p.getNextReviewDate(),
                p.getLastAuditSignoffDate(),
                p.getAttestationRate(),
                p.isHasAiGap(),
                p.getExecutiveSummary(),
                splitLines(p.getKeyClauses()),
                splitCsv(p.getIsoControls()),
                splitCsv(p.getPciRequirements()),
                splitCsv(p.getLinkedRisks()),
                splitCsv(p.getLinkedExceptions()),
                revList);
    }

    private WorkflowCardResponse toWorkflowCard(GovernancePolicy p) {
        int cur = p.getWorkflowStep();
        List<WorkflowStepItem> steps = List.of(
                new WorkflowStepItem(1, "Author", stepState(1, cur)),
                new WorkflowStepItem(2, "GRC Analyst", stepState(2, cur)),
                new WorkflowStepItem(3, "IT Director", stepState(3, cur)),
                new WorkflowStepItem(4, "CISO Publish", stepState(4, cur)));

        return new WorkflowCardResponse(
                p.getId(),
                p.getPolicyCode(),
                p.getVersion(),
                p.getTitle(),
                p.getLifecycleStage(),
                p.getLifecycleStage().getLabel(),
                p.getOwner(),
                p.getNextApprover() != null ? p.getNextApprover() : p.getApprover(),
                cur,
                p.getReviewerNote(),
                steps);
    }

    private String stepState(int step, int current) {
        if (step < current) {
            return "COMPLETED";
        }
        if (step == current) {
            return "ACTIVE";
        }
        return "PENDING";
    }

    private CampaignResponse toCampaignResponse(PolicyAttestationCampaign c) {
        int pending = Math.max(0, c.getAudienceTotal() - c.getCompletedCount());
        int rate = pct(c.getCompletedCount(), c.getAudienceTotal());
        return new CampaignResponse(
                c.getId(),
                c.getCampaignCode(),
                c.getPolicy().getId(),
                c.getPolicy().getPolicyCode(),
                c.getPolicy().getTitle(),
                c.getTitle(),
                c.getTargetAudience(),
                c.getAudienceTotal(),
                c.getCompletedCount(),
                pending,
                rate,
                c.getDueDate(),
                c.getStatus(),
                c.getStatus().getLabel(),
                c.getRemindersSent(),
                c.getLastReminderAt());
    }

    private AiGapItemResponse toGapResponse(PolicyAiGap g) {
        return new AiGapItemResponse(
                g.getId(),
                g.getGapCode(),
                g.getPolicy().getId(),
                g.getPolicy().getPolicyCode(),
                g.getPolicy().getTitle(),
                g.getFramework(),
                g.getControlRef(),
                g.getDescription(),
                g.getSeverity(),
                g.getStatus());
    }

    private void syncWorkflowStepForStage(GovernancePolicy p, LifecycleStage stage) {
        switch (stage) {
            case DRAFT -> p.setWorkflowStep(1);
            case UNDER_REVIEW, REVIEW_DUE -> p.setWorkflowStep(2);
            case AWAITING_APPROVAL -> p.setWorkflowStep(3);
            case PUBLISHED, RETIRED -> p.setWorkflowStep(4);
        }
    }

    private String bumpVersion(String current, VersionBumpType bump) {
        Matcher m = VERSION_PATTERN.matcher(current == null ? "v1.0" : current);
        int major = 1;
        int minor = 0;
        if (m.find()) {
            major = Integer.parseInt(m.group(1));
            minor = Integer.parseInt(m.group(2));
        }
        if (bump == VersionBumpType.MAJOR) {
            return "v" + (major + 1) + ".0";
        }
        return "v" + major + "." + (minor + 1);
    }

    private String nextPolicyCode() {
        int max = policies.findAllByOrderByPolicyCodeAsc().stream()
                .map(GovernancePolicy::getPolicyCode)
                .mapToInt(this::extractTrailingInt)
                .max()
                .orElse(0);
        return String.format("POL-%03d", max + 1);
    }

    private String nextCampaignCode() {
        int max = campaigns.findAllByOrderByCampaignCodeAsc().stream()
                .map(PolicyAttestationCampaign::getCampaignCode)
                .mapToInt(this::extractTrailingInt)
                .max()
                .orElse(0);
        return String.format("CMP-%02d", max + 1);
    }

    private int extractTrailingInt(String code) {
        if (code == null) {
            return 0;
        }
        Matcher m = CODE_NUM_PATTERN.matcher(code);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    private String cleanAudienceLabel(String raw) {
        return raw.replaceAll("\\s*\\(\\d+\\)\\s*", "").trim();
    }

    private int resolveAudienceTotal(String rawAudience, Integer explicitTotal) {
        if (explicitTotal != null && explicitTotal > 0) {
            return explicitTotal;
        }
        Matcher m = AUDIENCE_COUNT_PATTERN.matcher(rawAudience == null ? "" : rawAudience);
        if (m.find()) {
            return Integer.parseInt(m.group(1));
        }
        return 100;
    }

    private void applyMappedControls(GovernancePolicy p, String mappedControls) {
        if (mappedControls == null || mappedControls.isBlank()) {
            p.setIsoControls("");
            p.setPciRequirements("");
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
        p.setIsoControls(String.join(",", iso));
        p.setPciRequirements(String.join(",", pci));
    }

    private boolean matchesFramework(GovernancePolicy p, String fw) {
        if (fw.isEmpty() || "ALL".equals(fw)) {
            return true;
        }
        if (fw.contains("ISO")) {
            return !splitCsv(p.getIsoControls()).isEmpty();
        }
        if (fw.contains("PCI")) {
            return !splitCsv(p.getPciRequirements()).isEmpty();
        }
        return true;
    }

    private boolean matchesSearch(GovernancePolicy p, String q) {
        return contains(p.getPolicyCode(), q)
                || contains(p.getTitle(), q)
                || contains(p.getOwner(), q)
                || contains(p.getApprover(), q)
                || contains(p.getIsoControls(), q)
                || contains(p.getPciRequirements(), q);
    }

    private boolean contains(String value, String q) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(q);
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

    private String joinCsv(List<String> items) {
        if (items == null || items.isEmpty()) {
            return "";
        }
        return items.stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.joining(","));
    }

    private List<String> splitLines(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split("\\r?\\n"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private String joinLines(List<String> items) {
        if (items == null || items.isEmpty()) {
            return "";
        }
        return items.stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.joining("\n"));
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
