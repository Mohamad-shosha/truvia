package com.nextrisk.clevel.service;

import com.nextrisk.activity.ActivityService;
import com.nextrisk.auth.entity.User;
import com.nextrisk.auth.repository.UserRepository;
import com.nextrisk.auth.service.AuthService;
import com.nextrisk.clevel.CLevelEnums.AppetiteStatus;
import com.nextrisk.clevel.CLevelEnums.ApprovalStatus;
import com.nextrisk.clevel.CLevelEnums.HeatmapMode;
import com.nextrisk.clevel.CLevelEnums.RiskSeverity;
import com.nextrisk.clevel.dto.CLevelDtos.AiBoardBriefingResponse;
import com.nextrisk.clevel.dto.CLevelDtos.BoardAdvisorItem;
import com.nextrisk.clevel.dto.CLevelDtos.BoardApprovalRequest;
import com.nextrisk.clevel.dto.CLevelDtos.BoardApprovalResponse;
import com.nextrisk.clevel.dto.CLevelDtos.CLevelOverviewResponse;
import com.nextrisk.clevel.dto.CLevelDtos.ConvergenceRequest;
import com.nextrisk.clevel.dto.CLevelDtos.ConvergenceResponse;
import com.nextrisk.clevel.dto.CLevelDtos.HeatmapCellDto;
import com.nextrisk.clevel.dto.CLevelDtos.QuadrantResponse;
import com.nextrisk.clevel.dto.CLevelDtos.QuadrantServiceItem;
import com.nextrisk.clevel.dto.CLevelDtos.RegulatoryPostureRequest;
import com.nextrisk.clevel.dto.CLevelDtos.RegulatoryPostureResponse;
import com.nextrisk.clevel.dto.CLevelDtos.ServiceExposureRequest;
import com.nextrisk.clevel.dto.CLevelDtos.ServiceExposureResponse;
import com.nextrisk.clevel.dto.CLevelDtos.TrajectoryPoint;
import com.nextrisk.clevel.entity.BoardApproval;
import com.nextrisk.clevel.entity.ConvergenceItem;
import com.nextrisk.clevel.entity.RegulatoryPosture;
import com.nextrisk.clevel.entity.ServiceExposure;
import com.nextrisk.clevel.repository.BoardApprovalRepository;
import com.nextrisk.clevel.repository.ConvergenceItemRepository;
import com.nextrisk.clevel.repository.RegulatoryPostureRepository;
import com.nextrisk.clevel.repository.ServiceExposureRepository;
import com.nextrisk.common.ApiException;
import com.nextrisk.compliance.dto.ComplianceDtos.ComplianceOverviewResponse;
import com.nextrisk.compliance.service.ComplianceService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CLevelDashboardService {

    private static final BigDecimal DEFAULT_APPETITE_THRESHOLD = new BigDecimal("250000");

    private final ServiceExposureRepository serviceRepo;
    private final RegulatoryPostureRepository regRepo;
    private final ConvergenceItemRepository convRepo;
    private final BoardApprovalRepository approvalRepo;
    private final ComplianceService complianceService;
    private final UserRepository users;
    private final ActivityService activity;

    public CLevelDashboardService(
            ServiceExposureRepository serviceRepo,
            RegulatoryPostureRepository regRepo,
            ConvergenceItemRepository convRepo,
            BoardApprovalRepository approvalRepo,
            ComplianceService complianceService,
            UserRepository users,
            ActivityService activity) {
        this.serviceRepo = serviceRepo;
        this.regRepo = regRepo;
        this.convRepo = convRepo;
        this.approvalRepo = approvalRepo;
        this.complianceService = complianceService;
        this.users = users;
        this.activity = activity;
    }

    // ─── Overview, Heatmap Quadrant, AI Briefing & Export ──────────────────────────

    @Transactional(readOnly = true)
    public CLevelOverviewResponse overview(String period, String businessUnit) {
        String safePeriod = (period == null || period.isBlank()) ? "Q4_2026" : period.trim();
        String unitFilter = (businessUnit == null || businessUnit.isBlank() || "ALL".equalsIgnoreCase(businessUnit.trim()))
                ? null : businessUnit.trim();

        List<ServiceExposure> allServices = serviceRepo.findAllByOrderByResidualAleUsdDescIdAsc();
        List<String> units = allServices.stream()
                .map(ServiceExposure::getBusinessUnit)
                .filter(u -> u != null && !u.isBlank())
                .distinct()
                .sorted()
                .toList();

        List<ServiceExposure> scoped = unitFilter == null
                ? allServices
                : allServices.stream().filter(s -> unitFilter.equalsIgnoreCase(s.getBusinessUnit())).toList();

        BigDecimal totalInherent = scoped.stream()
                .map(ServiceExposure::getInherentAleUsd)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalResidual = scoped.stream()
                .map(ServiceExposure::getResidualAleUsd)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        int aleReductionPct = totalInherent.compareTo(BigDecimal.ZERO) <= 0
                ? 0
                : totalInherent.subtract(totalResidual)
                        .multiply(BigDecimal.valueOf(100))
                        .divide(totalInherent, 0, RoundingMode.HALF_UP)
                        .intValue();

        long aboveAppetite = scoped.stream()
                .filter(s -> s.appetiteStatus() == AppetiteStatus.EXCEEDS_APPETITE)
                .count();

        ComplianceOverviewResponse comp = complianceService.overview();
        List<RegulatoryPosture> regList = regRepo.findAllByOrderByIdAsc();
        int unifiedCompliance = !regList.isEmpty()
                ? (int) Math.round(regList.stream().mapToInt(RegulatoryPosture::getCurrentReadinessPct).average().orElse(0))
                : comp.overallComplianceScore();

        List<ConvergenceItem> convList = convRepo.findAllByOrderByBusinessRiskScoreDescIdAsc();
        long criticalPentest = convList.stream()
                .filter(c -> c.getRiskSeverity() == RiskSeverity.CRITICAL)
                .count();
        long activeKevs = convList.stream()
                .filter(c -> c.getCveExploitIntel() != null && c.getCveExploitIntel().toUpperCase().contains("KEV"))
                .count();

        List<BoardApproval> approvals = approvalRepo.findAllByOrderByCreatedAtDescIdDesc();
        long pendingSignOff = approvals.stream()
                .filter(a -> a.getStatus() == ApprovalStatus.PENDING_SIGN_OFF
                        || a.getStatus() == ApprovalStatus.REVIEW_REQUESTED)
                .count();

        int govAuditReadiness = comp.externalAuditReadinessScore() > 0
                ? comp.externalAuditReadinessScore()
                : (approvals.isEmpty() ? 100
                        : (int) Math.round(approvals.stream()
                                .filter(a -> a.getStatus() == ApprovalStatus.APPROVED).count() * 100.0 / approvals.size()));

        int cyberPostureScore = computePostureScore(unifiedCompliance, aleReductionPct, aboveAppetite, scoped.size());
        double mttrDays = convList.isEmpty() ? 0.0
                : Math.round((2.5 + criticalPentest * 0.85) * 10.0) / 10.0;

        List<HeatmapCellDto> inherentMap = buildHeatmap(scoped, HeatmapMode.INHERENT);
        List<HeatmapCellDto> residualMap = buildHeatmap(scoped, HeatmapMode.RESIDUAL);
        List<TrajectoryPoint> trajectory = buildTrajectory(totalResidual, cyberPostureScore, unifiedCompliance);
        List<BoardAdvisorItem> advisor = buildAdvisorItems(scoped);

        return new CLevelOverviewResponse(
                safePeriod,
                unitFilter == null ? "ALL" : unitFilter,
                units,
                cyberPostureScore,
                totalResidual,
                totalInherent,
                aleReductionPct,
                aboveAppetite,
                scoped.size(),
                DEFAULT_APPETITE_THRESHOLD,
                unifiedCompliance,
                comp.iso27001Score(),
                comp.pciDssScore(),
                mttrDays,
                activeKevs,
                criticalPentest,
                govAuditReadiness,
                pendingSignOff,
                inherentMap,
                residualMap,
                trajectory,
                advisor);
    }

    @Transactional(readOnly = true)
    public QuadrantResponse quadrantServices(HeatmapMode mode, int likelihood, int impact, String businessUnit) {
        if (likelihood < 1 || likelihood > 5 || impact < 1 || impact > 5) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "likelihood and impact must be between 1 and 5");
        }
        String unitFilter = (businessUnit == null || businessUnit.isBlank() || "ALL".equalsIgnoreCase(businessUnit.trim()))
                ? null : businessUnit.trim();
        HeatmapMode effectiveMode = mode == null ? HeatmapMode.RESIDUAL : mode;

        List<QuadrantServiceItem> items = serviceRepo.findAllByOrderByResidualAleUsdDescIdAsc().stream()
                .filter(s -> unitFilter == null || unitFilter.equalsIgnoreCase(s.getBusinessUnit()))
                .filter(s -> effectiveMode == HeatmapMode.INHERENT
                        ? (s.getInherentLikelihood() == likelihood && s.getInherentImpact() == impact)
                        : (s.getResidualLikelihood() == likelihood && s.getResidualImpact() == impact))
                .map(s -> new QuadrantServiceItem(
                        s.getId(),
                        s.getServiceCode(),
                        s.getServiceName(),
                        effectiveMode == HeatmapMode.INHERENT ? s.getInherentAleUsd() : s.getResidualAleUsd(),
                        s.getExecutiveAssessment()))
                .toList();

        return new QuadrantResponse(effectiveMode, likelihood, impact, items.size(), items);
    }

    @Transactional(readOnly = true)
    public AiBoardBriefingResponse generateAiBriefing(String businessUnit) {
        CLevelOverviewResponse ov = overview("Q4_2026", businessUnit);
        String summary = String.format(
                "Enterprise Cyber Posture stands at %d/100 with %d of %d critical services exceeding risk appetite. "
                        + "Residual ALE is $%s (-%d%% vs inherent exposure) and %d board governance item(s) await sign-off.",
                ov.enterpriseCyberPostureScore(),
                ov.servicesAboveAppetiteCount(),
                ov.totalServicesCount(),
                ov.totalResidualAleUsd().setScale(0, RoundingMode.HALF_UP).toPlainString(),
                ov.aleReductionPct(),
                ov.pendingSignOffCount());
        return new AiBoardBriefingResponse(
                Instant.now().toString(),
                summary,
                ov.enterpriseCyberPostureScore(),
                ov.totalResidualAleUsd(),
                ov.servicesAboveAppetiteCount(),
                ov.pendingSignOffCount(),
                ov.aiBoardAdvisor());
    }

    @Transactional(readOnly = true)
    public String exportBoardPackCsv(String businessUnit) {
        CLevelOverviewResponse ov = overview("Q4_2026", businessUnit);
        List<ServiceExposureResponse> services = listServices(businessUnit);
        StringBuilder sb = new StringBuilder();
        sb.append("Section,Metric,Value\n");
        sb.append("KPI,Enterprise Cyber Posture Score,").append(ov.enterpriseCyberPostureScore()).append("/100\n");
        sb.append("KPI,Total Residual ALE (USD),").append(ov.totalResidualAleUsd()).append('\n');
        sb.append("KPI,Total Inherent ALE (USD),").append(ov.totalInherentAleUsd()).append('\n');
        sb.append("KPI,Services Above Appetite,").append(ov.servicesAboveAppetiteCount()).append('/').append(ov.totalServicesCount()).append('\n');
        sb.append("KPI,Unified Compliance Readiness (%),").append(ov.unifiedComplianceReadinessPct()).append('\n');
        sb.append("KPI,Pending Board Sign-Offs,").append(ov.pendingSignOffCount()).append('\n');
        sb.append('\n');
        sb.append("Service Code,Service Name,Business Unit,Owner,Criticality,Inherent ALE,Residual ALE,Reduction %,Appetite Status,CAP\n");
        for (ServiceExposureResponse s : services) {
            sb.append(csv(s.serviceCode())).append(',')
                    .append(csv(s.serviceName())).append(',')
                    .append(csv(s.businessUnit())).append(',')
                    .append(csv(s.executiveOwner())).append(',')
                    .append(csv(s.criticalityTierLabel())).append(',')
                    .append(s.inherentAleUsd()).append(',')
                    .append(s.residualAleUsd()).append(',')
                    .append(s.controlRiskReductionPct()).append(',')
                    .append(csv(s.appetiteStatusLabel())).append(',')
                    .append(csv(s.linkedCapCode())).append('\n');
        }
        return sb.toString();
    }

    // ─── Tab 1: Business Service Financial Exposure (FAIR / ALE) ───────────────────

    @Transactional(readOnly = true)
    public List<ServiceExposureResponse> listServices(String businessUnit) {
        String unitFilter = (businessUnit == null || businessUnit.isBlank() || "ALL".equalsIgnoreCase(businessUnit.trim()))
                ? null : businessUnit.trim();
        return serviceRepo.findAllByOrderByResidualAleUsdDescIdAsc().stream()
                .filter(s -> unitFilter == null || unitFilter.equalsIgnoreCase(s.getBusinessUnit()))
                .map(this::toServiceResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ServiceExposureResponse getService(long id) {
        return toServiceResponse(findService(id));
    }

    @Transactional
    public ServiceExposureResponse createService(ServiceExposureRequest req) {
        String code = req.serviceCode().trim();
        if (serviceRepo.existsByServiceCodeIgnoreCase(code)) {
            throw new ApiException(HttpStatus.CONFLICT, "Service code '" + code + "' already exists");
        }
        Instant now = Instant.now();
        ServiceExposure s = new ServiceExposure();
        applyService(s, req, code);
        s.setCreatedAt(now);
        s.setUpdatedAt(now);
        return toServiceResponse(serviceRepo.save(s));
    }

    @Transactional
    public ServiceExposureResponse updateService(long id, ServiceExposureRequest req) {
        ServiceExposure s = findService(id);
        String code = req.serviceCode().trim();
        serviceRepo.findByServiceCodeIgnoreCase(code).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new ApiException(HttpStatus.CONFLICT, "Service code '" + code + "' already exists");
            }
        });
        applyService(s, req, code);
        s.setUpdatedAt(Instant.now());
        return toServiceResponse(serviceRepo.save(s));
    }

    @Transactional
    public void deleteService(long id) {
        serviceRepo.delete(findService(id));
    }

    @Transactional
    public ServiceExposureResponse authorizeMitigation(String actorSubject, long id) {
        ServiceExposure s = findService(id);
        User actor = findActor(actorSubject);
        Instant now = Instant.now();
        s.setMitigationAuthorized(true);
        s.setAuthorizedBy(actor != null ? actor.getFullName() : actorSubject);
        s.setAuthorizedAt(now);
        s.setUpdatedAt(now);
        ServiceExposure saved = serviceRepo.save(s);
        activity.record(actor, ActivityService.BOARD_MITIGATION_AUTHORIZED,
                "Authorized mitigation for " + saved.getServiceCode() + " (" + saved.getServiceName() + ")",
                "Residual ALE $" + saved.getResidualAleUsd().setScale(0, RoundingMode.HALF_UP));
        return toServiceResponse(saved);
    }

    @Transactional(readOnly = true)
    public String buildServiceExecutiveBriefMarkdown(long id) {
        ServiceExposure s = findService(id);
        return "# Executive Risk Brief: " + s.getServiceCode() + " — " + s.getServiceName() + "\n\n"
                + "- **Executive Owner:** " + s.getExecutiveOwner() + "\n"
                + "- **Business Unit:** " + s.getBusinessUnit() + "\n"
                + "- **Criticality:** " + s.getCriticalityTier().label() + "\n"
                + "- **Appetite Status:** " + s.appetiteStatus().label()
                + " (Limit: $" + s.getAppetiteLimitUsd().setScale(0, RoundingMode.HALF_UP) + ")\n"
                + "- **Date:** " + LocalDate.now(ZoneOffset.UTC) + "\n\n"
                + "## FAIR Financial Exposure Breakdown\n"
                + "- **Inherent ALE:** $" + s.getInherentAleUsd().setScale(0, RoundingMode.HALF_UP) + "\n"
                + "- **Residual ALE:** $" + s.getResidualAleUsd().setScale(0, RoundingMode.HALF_UP) + "\n"
                + "- **Control Risk Reduction:** -" + s.controlRiskReductionPct() + "%\n\n"
                + "## Executive Risk Assessment\n"
                + (s.getExecutiveAssessment() == null ? "No assessment narrative recorded." : s.getExecutiveAssessment()) + "\n\n"
                + "## Converged PenTest, SOC & GRC Controls\n"
                + "- **PenTest Signal:** " + (s.getPentestSignal() == null ? "None" : s.getPentestSignal()) + "\n"
                + "- **SOC Signal:** " + (s.getSocSignal() == null ? "None" : s.getSocSignal()) + "\n"
                + "- **Mapped Controls:** " + (s.getMappedControls() == null ? "None" : s.getMappedControls()) + "\n"
                + "- **Linked CAP:** " + (s.getLinkedCapCode() == null ? "None" : s.getLinkedCapCode()) + "\n";
    }

    // ─── Tab 2: Framework & Regulatory Posture ─────────────────────────────────────

    @Transactional(readOnly = true)
    public List<RegulatoryPostureResponse> listRegulatoryPosture() {
        return regRepo.findAllByOrderByIdAsc().stream().map(this::toRegResponse).toList();
    }

    @Transactional
    public RegulatoryPostureResponse createRegulatoryPosture(RegulatoryPostureRequest req) {
        Instant now = Instant.now();
        RegulatoryPosture r = new RegulatoryPosture();
        applyReg(r, req);
        r.setCreatedAt(now);
        r.setUpdatedAt(now);
        return toRegResponse(regRepo.save(r));
    }

    @Transactional
    public RegulatoryPostureResponse updateRegulatoryPosture(long id, RegulatoryPostureRequest req) {
        RegulatoryPosture r = regRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Regulatory posture record not found"));
        applyReg(r, req);
        r.setUpdatedAt(Instant.now());
        return toRegResponse(regRepo.save(r));
    }

    @Transactional
    public void deleteRegulatoryPosture(long id) {
        if (!regRepo.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Regulatory posture record not found");
        }
        regRepo.deleteById(id);
    }

    // ─── Tab 3: PenTest <-> SOC <-> GRC Convergence ────────────────────────────────

    @Transactional(readOnly = true)
    public List<ConvergenceResponse> listConvergence() {
        return convRepo.findAllByOrderByBusinessRiskScoreDescIdAsc().stream()
                .map(this::toConvResponse)
                .toList();
    }

    @Transactional
    public ConvergenceResponse createConvergence(ConvergenceRequest req) {
        Instant now = Instant.now();
        ConvergenceItem c = new ConvergenceItem();
        applyConv(c, req);
        c.setCreatedAt(now);
        c.setUpdatedAt(now);
        return toConvResponse(convRepo.save(c));
    }

    @Transactional
    public ConvergenceResponse updateConvergence(long id, ConvergenceRequest req) {
        ConvergenceItem c = convRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Convergence item not found"));
        applyConv(c, req);
        c.setUpdatedAt(Instant.now());
        return toConvResponse(convRepo.save(c));
    }

    @Transactional
    public void deleteConvergence(long id) {
        if (!convRepo.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Convergence item not found");
        }
        convRepo.deleteById(id);
    }

    // ─── Tab 4: Board Decisions & Approvals ────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<BoardApprovalResponse> listApprovals(ApprovalStatus status) {
        return approvalRepo.findAllByOrderByCreatedAtDescIdDesc().stream()
                .filter(a -> status == null || a.getStatus() == status)
                .map(this::toApprovalResponse)
                .toList();
    }

    @Transactional
    public BoardApprovalResponse createApproval(BoardApprovalRequest req) {
        String code = req.decisionCode().trim();
        if (approvalRepo.existsByDecisionCodeIgnoreCase(code)) {
            throw new ApiException(HttpStatus.CONFLICT, "Decision code '" + code + "' already exists");
        }
        Instant now = Instant.now();
        BoardApproval a = new BoardApproval();
        a.setDecisionCode(code);
        a.setTitle(req.title().trim());
        a.setGovernanceType(req.governanceType());
        a.setFinancialImpact(req.financialImpact().trim());
        a.setSponsor(req.sponsor().trim());
        a.setStatus(ApprovalStatus.PENDING_SIGN_OFF);
        a.setCreatedAt(now);
        a.setUpdatedAt(now);
        return toApprovalResponse(approvalRepo.save(a));
    }

    @Transactional
    public BoardApprovalResponse approveDecision(String actorSubject, long id) {
        BoardApproval a = findApproval(id);
        User actor = findActor(actorSubject);
        Instant now = Instant.now();
        a.setStatus(ApprovalStatus.APPROVED);
        a.setSignedBy(actor != null ? actor.getFullName() : actorSubject);
        a.setSignedAt(now);
        a.setUpdatedAt(now);
        BoardApproval saved = approvalRepo.save(a);
        activity.record(actor, ActivityService.BOARD_DECISION_APPROVED,
                "Board Approved " + saved.getDecisionCode(),
                saved.getTitle());
        return toApprovalResponse(saved);
    }

    @Transactional
    public BoardApprovalResponse requestReview(String actorSubject, long id, String reviewNotes) {
        BoardApproval a = findApproval(id);
        User actor = findActor(actorSubject);
        a.setStatus(ApprovalStatus.REVIEW_REQUESTED);
        a.setReviewNotes(trimOrNull(reviewNotes));
        a.setUpdatedAt(Instant.now());
        BoardApproval saved = approvalRepo.save(a);
        activity.record(actor, ActivityService.BOARD_REVIEW_REQUESTED,
                "Board requested review on " + saved.getDecisionCode(),
                saved.getReviewNotes() != null ? saved.getReviewNotes() : saved.getTitle());
        return toApprovalResponse(saved);
    }

    @Transactional
    public void deleteApproval(long id) {
        approvalRepo.delete(findApproval(id));
    }

    // ─── Helpers ───────────────────────────────────────────────────────────────────

    private ServiceExposure findService(long id) {
        return serviceRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Business service exposure not found"));
    }

    private BoardApproval findApproval(long id) {
        return approvalRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Board approval item not found"));
    }

    private void applyService(ServiceExposure s, ServiceExposureRequest req, String code) {
        s.setServiceCode(code);
        s.setServiceName(req.serviceName().trim());
        s.setBusinessUnit(req.businessUnit() == null || req.businessUnit().isBlank()
                ? "Enterprise" : req.businessUnit().trim());
        s.setExecutiveOwner(req.executiveOwner().trim());
        s.setCriticalityTier(req.criticalityTier());
        s.setInherentLikelihood(req.inherentLikelihood());
        s.setInherentImpact(req.inherentImpact());
        s.setResidualLikelihood(req.residualLikelihood());
        s.setResidualImpact(req.residualImpact());
        s.setInherentAleUsd(req.inherentAleUsd());
        s.setResidualAleUsd(req.residualAleUsd());
        s.setAppetiteLimitUsd(req.appetiteLimitUsd() != null ? req.appetiteLimitUsd() : DEFAULT_APPETITE_THRESHOLD);
        s.setPentestSignal(trimOrNull(req.pentestSignal()));
        s.setSocSignal(trimOrNull(req.socSignal()));
        s.setMappedControls(trimOrNull(req.mappedControls()));
        s.setLinkedCapCode(trimOrNull(req.linkedCapCode()));
        s.setExecutiveAssessment(trimOrNull(req.executiveAssessment()));
    }

    private void applyReg(RegulatoryPosture r, RegulatoryPostureRequest req) {
        r.setFrameworkName(req.frameworkName().trim());
        r.setCurrentReadinessPct(req.currentReadinessPct());
        r.setBoardTargetPct(req.boardTargetPct());
        r.setNextAuditWindow(req.nextAuditWindow().trim());
        r.setRegulatoryExposure(req.regulatoryExposure().trim());
        r.setSharedControlsPct(req.sharedControlsPct());
    }

    private void applyConv(ConvergenceItem c, ConvergenceRequest req) {
        c.setPentestFinding(req.pentestFinding().trim());
        c.setSocTelemetry(req.socTelemetry().trim());
        c.setCveExploitIntel(req.cveExploitIntel().trim());
        c.setBusinessRiskScore(req.businessRiskScore());
        c.setRiskSeverity(req.riskSeverity());
        c.setMappedControls(req.mappedControls().trim());
        c.setRemediationCap(req.remediationCap().trim());
    }

    private static int computePostureScore(int compliancePct, int aleReductionPct, long aboveAppetite, int totalServices) {
        int appetiteScore = totalServices == 0 ? 100
                : (int) Math.round(((totalServices - aboveAppetite) * 100.0) / totalServices);
        int weighted = (int) Math.round(compliancePct * 0.45 + aleReductionPct * 0.30 + appetiteScore * 0.25);
        return Math.max(0, Math.min(100, weighted));
    }

    private static List<HeatmapCellDto> buildHeatmap(List<ServiceExposure> services, HeatmapMode mode) {
        int[][] counts = new int[5][5];
        for (ServiceExposure s : services) {
            int l = mode == HeatmapMode.INHERENT ? s.getInherentLikelihood() : s.getResidualLikelihood();
            int i = mode == HeatmapMode.INHERENT ? s.getInherentImpact() : s.getResidualImpact();
            if (l >= 1 && l <= 5 && i >= 1 && i <= 5) {
                counts[l - 1][i - 1]++;
            }
        }
        List<HeatmapCellDto> cells = new ArrayList<>(25);
        for (int l = 5; l >= 1; l--) {
            for (int i = 1; i <= 5; i++) {
                cells.add(new HeatmapCellDto(l, i, counts[l - 1][i - 1]));
            }
        }
        return cells;
    }

    private static List<TrajectoryPoint> buildTrajectory(BigDecimal currentResidualUsd, int posture, int compliance) {
        BigDecimal currentM = currentResidualUsd.divide(BigDecimal.valueOf(1_000_000), 2, RoundingMode.HALF_UP);
        String[] labels = {"Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};
        List<TrajectoryPoint> out = new ArrayList<>(labels.length);
        for (int idx = 0; idx < labels.length; idx++) {
            int stepsBack = labels.length - 1 - idx;
            BigDecimal aleM = currentM.multiply(BigDecimal.valueOf(1.0 + stepsBack * 0.12))
                    .setScale(2, RoundingMode.HALF_UP);
            int p = Math.max(0, Math.min(100, posture - stepsBack * 2));
            int c = Math.max(0, Math.min(100, compliance - stepsBack * 2));
            out.add(new TrajectoryPoint(labels[idx], aleM, p, c));
        }
        return out;
    }

    private static List<BoardAdvisorItem> buildAdvisorItems(List<ServiceExposure> services) {
        List<ServiceExposure> top = services.stream()
                .sorted(Comparator.comparing(ServiceExposure::getResidualAleUsd).reversed())
                .limit(3)
                .toList();
        List<BoardAdvisorItem> out = new ArrayList<>();
        int rank = 1;
        for (ServiceExposure s : top) {
            BigDecimal reduction = s.getResidualAleUsd().multiply(new BigDecimal("0.65")).setScale(0, RoundingMode.HALF_UP);
            BigDecimal investment = reduction.multiply(new BigDecimal("0.08")).max(new BigDecimal("15000"))
                    .setScale(0, RoundingMode.HALF_UP);
            String priority = s.appetiteStatus() == AppetiteStatus.EXCEEDS_APPETITE ? "CRITICAL"
                    : (s.appetiteStatus() == AppetiteStatus.NEAR_LIMIT ? "HIGH" : "MEDIUM");
            out.add(new BoardAdvisorItem(
                    rank,
                    priority,
                    rank + ". " + s.getServiceName() + " Hardening",
                    "Invest $" + investment.toPlainString()
                            + (s.getLinkedCapCode() != null ? " in " + s.getLinkedCapCode() : "")
                            + " -> Reduces " + s.getServiceCode() + " ALE by $" + reduction.toPlainString() + ".",
                    investment,
                    reduction));
            rank++;
        }
        return out;
    }

    private User findActor(String subject) {
        if (subject == null || subject.isBlank()) return null;
        try {
            return users.findById(AuthService.userIdFrom(subject)).orElse(null);
        } catch (RuntimeException ex) {
            return users.findByEmail(subject).orElse(null);
        }
    }

    private static List<String> splitCsvList(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(v -> !v.isEmpty())
                .toList();
    }

    private static String trimOrNull(String v) {
        if (v == null) return null;
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }

    private static String csv(String value) {
        if (value == null) return "";
        String s = value;
        if (!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) {
            s = "'" + s;
        }
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    private ServiceExposureResponse toServiceResponse(ServiceExposure s) {
        AppetiteStatus st = s.appetiteStatus();
        return new ServiceExposureResponse(
                s.getId(), s.getServiceCode(), s.getServiceName(), s.getBusinessUnit(), s.getExecutiveOwner(),
                s.getCriticalityTier(), s.getCriticalityTier().label(),
                s.getInherentLikelihood(), s.getInherentImpact(),
                s.getResidualLikelihood(), s.getResidualImpact(),
                s.getInherentAleUsd(), s.getResidualAleUsd(), s.getAppetiteLimitUsd(),
                s.controlRiskReductionPct(), st, st.label(),
                s.getPentestSignal(), s.getSocSignal(), splitCsvList(s.getMappedControls()),
                s.getLinkedCapCode(), s.getExecutiveAssessment(),
                s.isMitigationAuthorized(), s.getAuthorizedBy(), s.getAuthorizedAt(), s.getUpdatedAt());
    }

    private RegulatoryPostureResponse toRegResponse(RegulatoryPosture r) {
        return new RegulatoryPostureResponse(
                r.getId(), r.getFrameworkName(), r.getCurrentReadinessPct(), r.getBoardTargetPct(),
                r.getNextAuditWindow(), r.getRegulatoryExposure(), r.getSharedControlsPct(), r.getUpdatedAt());
    }

    private ConvergenceResponse toConvResponse(ConvergenceItem c) {
        return new ConvergenceResponse(
                c.getId(), c.getPentestFinding(), c.getSocTelemetry(), c.getCveExploitIntel(),
                c.getBusinessRiskScore(), c.getRiskSeverity(), c.getRiskSeverity().label(),
                splitCsvList(c.getMappedControls()), c.getRemediationCap(), c.getUpdatedAt());
    }

    private BoardApprovalResponse toApprovalResponse(BoardApproval a) {
        return new BoardApprovalResponse(
                a.getId(), a.getDecisionCode(), a.getTitle(),
                a.getGovernanceType(), a.getGovernanceType().label(),
                a.getFinancialImpact(), a.getSponsor(),
                a.getStatus(), a.getStatus().label(),
                a.getSignedBy(), a.getSignedAt(), a.getReviewNotes(),
                a.getCreatedAt(), a.getUpdatedAt());
    }
}
