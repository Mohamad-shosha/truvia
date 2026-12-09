package com.nextrisk.dashboard.service;

import com.nextrisk.activity.ActivityService;
import com.nextrisk.activity.ActivityService.ActivityResponse;
import com.nextrisk.asset.entity.Asset;
import com.nextrisk.asset.repository.AssetRepository;
import com.nextrisk.asset.repository.BusinessServiceRepository;
import com.nextrisk.auth.entity.User;
import com.nextrisk.auth.repository.UserRepository;
import com.nextrisk.auth.service.AuthService;
import com.nextrisk.common.ApiException;
import com.nextrisk.compliance.ComplianceEnums.ComplianceStatus;
import com.nextrisk.compliance.ComplianceEnums.GapSeverity;
import com.nextrisk.compliance.dto.ComplianceDtos.ComplianceOverviewResponse;
import com.nextrisk.compliance.entity.ComplianceControl;
import com.nextrisk.compliance.repository.ComplianceControlRepository;
import com.nextrisk.compliance.service.ComplianceService;
import com.nextrisk.dashboard.dto.ExecutiveDashboardDtos.ControlEffectivenessBreakdown;
import com.nextrisk.dashboard.dto.ExecutiveDashboardDtos.ExecutiveDashboardResponse;
import com.nextrisk.dashboard.dto.ExecutiveDashboardDtos.MatrixBand;
import com.nextrisk.dashboard.dto.ExecutiveDashboardDtos.MatrixCell;
import com.nextrisk.dashboard.dto.ExecutiveDashboardDtos.RecommendationResponse;
import com.nextrisk.dashboard.dto.ExecutiveDashboardDtos.RiskMatrixResponse;
import com.nextrisk.dashboard.dto.ExecutiveDashboardDtos.RiskMatrixUpdateRequest;
import com.nextrisk.dashboard.entity.DashboardRecommendation;
import com.nextrisk.dashboard.entity.DashboardRecommendation.Priority;
import com.nextrisk.dashboard.entity.DashboardRecommendation.Status;
import com.nextrisk.dashboard.entity.RiskMatrixConfig;
import com.nextrisk.dashboard.repository.DashboardRecommendationRepository;
import com.nextrisk.dashboard.repository.RiskMatrixConfigRepository;
import com.nextrisk.risk.dto.RiskDtos.RiskOverview;
import com.nextrisk.risk.dto.RiskDtos.RiskResponse;
import com.nextrisk.risk.dto.RiskDtos.TrendPoint;
import com.nextrisk.risk.service.RiskService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExecutiveDashboardService {

    private final RiskService riskService;
    private final ComplianceService complianceService;
    private final ComplianceControlRepository complianceControls;
    private final AssetRepository assets;
    private final BusinessServiceRepository businessServices;
    private final RiskMatrixConfigRepository matrixRepo;
    private final DashboardRecommendationRepository recRepo;
    private final ActivityService activity;
    private final UserRepository users;

    public ExecutiveDashboardService(
            RiskService riskService,
            ComplianceService complianceService,
            ComplianceControlRepository complianceControls,
            AssetRepository assets,
            BusinessServiceRepository businessServices,
            RiskMatrixConfigRepository matrixRepo,
            DashboardRecommendationRepository recRepo,
            ActivityService activity,
            UserRepository users) {
        this.riskService = riskService;
        this.complianceService = complianceService;
        this.complianceControls = complianceControls;
        this.assets = assets;
        this.businessServices = businessServices;
        this.matrixRepo = matrixRepo;
        this.recRepo = recRepo;
        this.activity = activity;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public ExecutiveDashboardResponse executiveOverview(int days) {
        RiskOverview risk = riskService.overview(days);
        ComplianceOverviewResponse comp = complianceService.overview();
        List<ComplianceControl> allControls = complianceControls.findAll();
        List<Asset> allAssets = assets.findAll();

        long effective = allControls.stream().filter(c -> c.getStatus() == ComplianceStatus.COMPLIANT).count();
        long partial = allControls.stream().filter(c -> c.getStatus() == ComplianceStatus.PARTIAL).count();
        long ineffective = allControls.stream().filter(c -> c.getStatus() == ComplianceStatus.NON_COMPLIANT).count();

        long openCveAssets = allAssets.stream().filter(a -> a.getOpenCveCount() > 0).count();
        long openIncidents = comp.openCriticalGaps() + comp.openHighGaps() + openCveAssets;
        long activeTriage = comp.openCriticalGaps() + allAssets.stream()
                .filter(a -> a.getOpenCveCount() > 0 && a.isInternetFacing())
                .count();

        RiskMatrixConfig cfg = matrixRepo.findById(RiskMatrixConfig.SINGLETON_ID)
                .orElseGet(RiskMatrixConfig::defaults);
        RiskMatrixResponse matrix = buildMatrixResponse(cfg, risk.heatmap());

        List<RecommendationResponse> pendingRecs = recRepo
                .findByStatusOrderByCreatedAtDescIdDesc(Status.PENDING).stream()
                .map(this::toRecResponse)
                .toList();

        List<ActivityResponse> recent = activity.recent(10);

        return new ExecutiveDashboardResponse(
                risk.days(),
                risk.activeRisks(),
                risk.activeRisksPrevious(),
                deltaPercent(risk.activeRisks(), risk.activeRisksPrevious()),
                businessServices.count(),
                risk.highRisks(),
                risk.highRisksPrevious(),
                deltaPercent(risk.highRisks(), risk.highRisksPrevious()),
                risk.criticalRisks(),
                comp.overallComplianceScore(),
                comp.iso27001Score(),
                comp.pciDssScore(),
                openIncidents,
                activeTriage,
                risk.riskScore(),
                risk.riskScorePrevious(),
                buildTrendSummary(risk.trend()),
                risk.trend(),
                risk.heatmap(),
                matrix,
                risk.byStatus(),
                risk.byInherentLevel(),
                new ControlEffectivenessBreakdown(effective, partial, ineffective),
                risk.topRisks(),
                pendingRecs,
                recent);
    }

    // ─── Risk Assessment Formula & Matrix (5x5 Calibration Modal) ──────────────────

    @Transactional(readOnly = true)
    public RiskMatrixResponse getRiskMatrix() {
        RiskOverview risk = riskService.overview(30);
        RiskMatrixConfig cfg = matrixRepo.findById(RiskMatrixConfig.SINGLETON_ID)
                .orElseGet(RiskMatrixConfig::defaults);
        return buildMatrixResponse(cfg, risk.heatmap());
    }

    @Transactional
    public RiskMatrixResponse updateRiskMatrix(String actorSubject, RiskMatrixUpdateRequest req) {
        if (req.lowMin() != 1 || req.criticalMax() != 25
                || req.lowMax() < req.lowMin()
                || req.mediumMin() != req.lowMax() + 1 || req.mediumMax() < req.mediumMin()
                || req.highMin() != req.mediumMax() + 1 || req.highMax() < req.highMin()
                || req.criticalMin() != req.highMax() + 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Threshold bands must cover scores 1..25 contiguously without gaps or overlaps");
        }
        User actor = findActor(actorSubject);
        RiskMatrixConfig cfg = matrixRepo.findById(RiskMatrixConfig.SINGLETON_ID)
                .orElseGet(RiskMatrixConfig::defaults);
        cfg.setId(RiskMatrixConfig.SINGLETON_ID);
        cfg.setLowMin(req.lowMin());
        cfg.setLowMax(req.lowMax());
        cfg.setMediumMin(req.mediumMin());
        cfg.setMediumMax(req.mediumMax());
        cfg.setHighMin(req.highMin());
        cfg.setHighMax(req.highMax());
        cfg.setCriticalMin(req.criticalMin());
        cfg.setCriticalMax(req.criticalMax());
        cfg.setUpdatedBy(actor != null ? actor.getFullName() : actorSubject);
        cfg.setUpdatedAt(Instant.now());
        RiskMatrixConfig saved = matrixRepo.save(cfg);

        activity.record(actor, ActivityService.RISK_MATRIX_UPDATED,
                "Calibrated 5x5 Risk Assessment Matrix",
                "Low " + saved.getLowMin() + "-" + saved.getLowMax()
                        + ", Medium " + saved.getMediumMin() + "-" + saved.getMediumMax()
                        + ", High " + saved.getHighMin() + "-" + saved.getHighMax()
                        + ", Critical " + saved.getCriticalMin() + "-" + saved.getCriticalMax());

        return buildMatrixResponse(saved, riskService.overview(30).heatmap());
    }

    // ─── AI Recommendations (Autonomous Engine) ────────────────────────────────────

    @Transactional(readOnly = true)
    public List<RecommendationResponse> listRecommendations(Status status) {
        List<DashboardRecommendation> list = status == null
                ? recRepo.findAllByOrderByCreatedAtDescIdDesc()
                : recRepo.findByStatusOrderByCreatedAtDescIdDesc(status);
        return list.stream().map(this::toRecResponse).toList();
    }

    @Transactional
    public List<RecommendationResponse> generateRecommendations() {
        List<DashboardRecommendation> existingPending = recRepo.findByStatusOrderByCreatedAtDescIdDesc(Status.PENDING);
        recRepo.deleteAll(existingPending);

        Instant now = Instant.now();
        List<DashboardRecommendation> fresh = new ArrayList<>();

        // 1. Internet-facing assets with open CVEs -> HIGH priority
        for (Asset a : assets.findAll()) {
            if (a.getOpenCveCount() > 0 && a.isInternetFacing()) {
                DashboardRecommendation r = new DashboardRecommendation();
                r.setPriority(Priority.HIGH);
                r.setTitle("Patch " + a.getName() + " urgently");
                r.setDescription(a.getOpenCveCount() + " open CVE(s) detected on internet-facing asset "
                        + (a.getCode() != null ? a.getCode() : a.getName()) + ".");
                r.setTargetType("ASSET");
                r.setTargetCode(a.getCode());
                r.setStatus(Status.PENDING);
                r.setCreatedAt(now);
                fresh.add(r);
                if (fresh.size() >= 3) break;
            }
        }

        // 2. Open Critical/High compliance gaps -> HIGH/MEDIUM priority
        for (ComplianceControl c : complianceControls.findAll()) {
            if (c.getStatus() != ComplianceStatus.COMPLIANT
                    && (c.getSeverity() == GapSeverity.CRITICAL || c.getSeverity() == GapSeverity.HIGH)) {
                DashboardRecommendation r = new DashboardRecommendation();
                r.setPriority(c.getSeverity() == GapSeverity.CRITICAL ? Priority.HIGH : Priority.MEDIUM);
                r.setTitle("Remediate " + c.getControlCode() + " compliance gap");
                r.setDescription(c.getTitle() + " (" + c.getFramework().label() + ") requires control closure.");
                r.setTargetType("COMPLIANCE");
                r.setTargetCode(c.getControlCode());
                r.setStatus(Status.PENDING);
                r.setCreatedAt(now);
                fresh.add(r);
                if (fresh.size() >= 5) break;
            }
        }

        // 3. Unmanaged assets -> LOW/MEDIUM hygiene recommendation
        long unmanaged = assets.findAll().stream().filter(a -> !a.isManaged()).count();
        if (unmanaged > 0) {
            DashboardRecommendation r = new DashboardRecommendation();
            r.setPriority(Priority.LOW);
            r.setTitle("Onboard " + unmanaged + " unmanaged asset(s) to monitoring");
            r.setDescription("Unmanaged infrastructure lacks telemetry coverage and baseline hardening checks.");
            r.setTargetType("ASSET");
            r.setTargetCode("INVENTORY");
            r.setStatus(Status.PENDING);
            r.setCreatedAt(now);
            fresh.add(r);
        }

        return recRepo.saveAll(fresh).stream().map(this::toRecResponse).toList();
    }

    @Transactional
    public RecommendationResponse applyRecommendation(String actorSubject, long id) {
        DashboardRecommendation rec = recRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Recommendation not found"));
        User actor = findActor(actorSubject);
        rec.setStatus(Status.APPLIED);
        rec.setAppliedBy(actor != null ? actor.getFullName() : actorSubject);
        rec.setAppliedAt(Instant.now());
        DashboardRecommendation saved = recRepo.save(rec);

        activity.record(actor, ActivityService.RECOMMENDATION_APPLIED,
                "Applied AI Recommendation: " + saved.getTitle(),
                saved.getDescription());
        return toRecResponse(saved);
    }

    @Transactional
    public RecommendationResponse dismissRecommendation(long id) {
        DashboardRecommendation rec = recRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Recommendation not found"));
        rec.setStatus(Status.DISMISSED);
        return toRecResponse(recRepo.save(rec));
    }

    // ─── CSV Export ────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public String exportExecutiveCsv(int days) {
        ExecutiveDashboardResponse d = executiveOverview(days);
        StringBuilder sb = new StringBuilder();
        sb.append("Section,Metric,Value\n");
        sb.append("KPI,Period Days,").append(d.days()).append('\n');
        sb.append("KPI,Total Active Risks,").append(d.totalRisks()).append('\n');
        sb.append("KPI,High Risks,").append(d.highRisks()).append('\n');
        sb.append("KPI,Critical Risks,").append(d.criticalRisks()).append('\n');
        sb.append("KPI,Compliance Score (%),").append(d.complianceScore()).append('\n');
        sb.append("KPI,Open Incidents & Findings,").append(d.openIncidents()).append('\n');
        sb.append("KPI,Risk Score (0-100),").append(d.riskScore() == null ? "0" : d.riskScore()).append('\n');
        sb.append('\n');
        sb.append("Risk ID,Title,Category,Business Service,Inherent Risk,Residual Risk,Treatment,Owner,Status\n");
        for (RiskResponse r : d.topRisks()) {
            sb.append(csv(r.code())).append(',')
                    .append(csv(r.title())).append(',')
                    .append(csv(r.category())).append(',')
                    .append(csv(r.businessService())).append(',')
                    .append(csv(r.inherentLevel().name())).append(',')
                    .append(csv(r.residualLevel().name())).append(',')
                    .append(csv(r.treatment().name())).append(',')
                    .append(csv(r.owner())).append(',')
                    .append(csv(r.status().name())).append('\n');
        }
        return sb.toString();
    }

    // ─── Helpers ───────────────────────────────────────────────────────────────────

    private RiskMatrixResponse buildMatrixResponse(RiskMatrixConfig cfg, int[][] heatmap) {
        List<MatrixBand> bands = List.of(
                new MatrixBand("CRITICAL", cfg.getCriticalMin(), cfg.getCriticalMax()),
                new MatrixBand("HIGH", cfg.getHighMin(), cfg.getHighMax()),
                new MatrixBand("MEDIUM", cfg.getMediumMin(), cfg.getMediumMax()),
                new MatrixBand("LOW", cfg.getLowMin(), cfg.getLowMax()));
        List<MatrixCell> cells = new ArrayList<>(25);
        for (int likelihood = 5; likelihood >= 1; likelihood--) {
            for (int impact = 1; impact <= 5; impact++) {
                int score = likelihood * impact;
                int count = (heatmap != null && heatmap.length == 5 && heatmap[likelihood - 1].length == 5)
                        ? heatmap[likelihood - 1][impact - 1]
                        : 0;
                cells.add(new MatrixCell(likelihood, impact, score, cfg.levelForScore(score), count));
            }
        }
        return new RiskMatrixResponse(
                cfg.getLowMin(), cfg.getLowMax(),
                cfg.getMediumMin(), cfg.getMediumMax(),
                cfg.getHighMin(), cfg.getHighMax(),
                cfg.getCriticalMin(), cfg.getCriticalMax(),
                cfg.getUpdatedBy(), cfg.getUpdatedAt(),
                bands, cells);
    }

    private static Integer deltaPercent(int current, Integer previous) {
        if (previous == null || previous == 0) {
            return null;
        }
        return (int) Math.round(((current - previous) * 100.0) / previous);
    }

    private static String buildTrendSummary(List<TrendPoint> trend) {
        if (trend == null || trend.isEmpty()) {
            return "No risk posture history recorded yet.";
        }
        if (trend.size() == 1) {
            BigDecimal score = trend.get(0).riskScore();
            return "Current enterprise risk posture score is " + (score == null ? "0" : score.stripTrailingZeros().toPlainString()) + ".";
        }
        BigDecimal first = trend.get(0).riskScore() == null ? BigDecimal.ZERO : trend.get(0).riskScore();
        BigDecimal last = trend.get(trend.size() - 1).riskScore() == null ? BigDecimal.ZERO : trend.get(trend.size() - 1).riskScore();
        BigDecimal diff = last.subtract(first);
        int cmp = diff.compareTo(BigDecimal.ZERO);
        if (cmp > 0) {
            return "Score rose from " + first.stripTrailingZeros().toPlainString()
                    + " to " + last.stripTrailingZeros().toPlainString()
                    + " (+" + diff.stripTrailingZeros().toPlainString() + ").";
        }
        if (cmp < 0) {
            return "Score improved from " + first.stripTrailingZeros().toPlainString()
                    + " to " + last.stripTrailingZeros().toPlainString()
                    + " (" + diff.stripTrailingZeros().toPlainString() + ").";
        }
        return "Score remained steady at " + last.stripTrailingZeros().toPlainString() + ".";
    }

    private User findActor(String subject) {
        if (subject == null || subject.isBlank()) {
            return null;
        }
        try {
            long id = AuthService.userIdFrom(subject);
            return users.findById(id).orElse(null);
        } catch (RuntimeException ex) {
            return users.findByEmail(subject).orElse(null);
        }
    }

    private RecommendationResponse toRecResponse(DashboardRecommendation r) {
        return new RecommendationResponse(
                r.getId(), r.getPriority(), r.getTitle(), r.getDescription(),
                r.getTargetType(), r.getTargetCode(), r.getStatus(),
                r.getAppliedBy(), r.getAppliedAt(), r.getCreatedAt());
    }

    private static String csv(String value) {
        if (value == null) return "";
        String s = value;
        if (!s.isEmpty() && ("=+-@\t\r".indexOf(s.charAt(0)) >= 0)) {
            s = "'" + s;
        }
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
