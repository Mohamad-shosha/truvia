package com.nextrisk.vendor.service;

import com.nextrisk.activity.ActivityService;
import com.nextrisk.auth.entity.User;
import com.nextrisk.auth.repository.UserRepository;
import com.nextrisk.common.ApiException;
import com.nextrisk.vendor.VendorEnums.AssessmentStatus;
import com.nextrisk.vendor.VendorEnums.RiskTier;
import com.nextrisk.vendor.VendorEnums.TprmLifecycleStage;
import com.nextrisk.vendor.VendorEnums.VendorCategory;
import com.nextrisk.vendor.VendorEnums.VendorStatus;
import com.nextrisk.vendor.dto.VendorDtos.ActionAckResponse;
import com.nextrisk.vendor.dto.VendorDtos.AiScanFinding;
import com.nextrisk.vendor.dto.VendorDtos.AiVendorScanResponse;
import com.nextrisk.vendor.dto.VendorDtos.ArtifactsUpdateRequest;
import com.nextrisk.vendor.dto.VendorDtos.AssessmentRowResponse;
import com.nextrisk.vendor.dto.VendorDtos.ConcentrationNode;
import com.nextrisk.vendor.dto.VendorDtos.ContractRowResponse;
import com.nextrisk.vendor.dto.VendorDtos.PostureMetric;
import com.nextrisk.vendor.dto.VendorDtos.StageUpdateRequest;
import com.nextrisk.vendor.dto.VendorDtos.TraceabilityRow;
import com.nextrisk.vendor.dto.VendorDtos.TraceabilityTabResponse;
import com.nextrisk.vendor.dto.VendorDtos.VendorAlert;
import com.nextrisk.vendor.dto.VendorDtos.VendorCreateRequest;
import com.nextrisk.vendor.dto.VendorDtos.VendorOverviewResponse;
import com.nextrisk.vendor.dto.VendorDtos.VendorPageResponse;
import com.nextrisk.vendor.dto.VendorDtos.VendorResponse;
import com.nextrisk.vendor.dto.VendorDtos.VendorUpdateRequest;
import com.nextrisk.vendor.entity.ThirdPartyVendor;
import com.nextrisk.vendor.repository.ThirdPartyVendorRepository;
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
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VendorService {

    private static final Pattern CODE_NUM_PATTERN = Pattern.compile("(\\d+)$");

    private final ThirdPartyVendorRepository repo;
    private final UserRepository users;
    private final ActivityService activity;

    public VendorService(
            ThirdPartyVendorRepository repo,
            UserRepository users,
            ActivityService activity) {
        this.repo = repo;
        this.users = users;
        this.activity = activity;
    }

    @Transactional
    public VendorOverviewResponse overview() {
        ensureSeeded();
        List<ThirdPartyVendor> all = repo.findAllByOrderByVendorCodeAsc();
        long total = all.size();
        long underReviewOrOnboarding = all.stream()
                .filter(v -> v.getVendorStatus() == VendorStatus.UNDER_REVIEW
                        || v.getLifecycleStage() == TprmLifecycleStage.DUE_DILIGENCE)
                .count();
        long critHigh = all.stream()
                .filter(v -> v.getRiskTier() == RiskTier.TIER_1_CRITICAL || v.getRiskTier() == RiskTier.TIER_2_HIGH)
                .count();
        long assessDue = all.stream()
                .filter(v -> v.getAssessmentStatus() != AssessmentStatus.COMPLETED)
                .count();
        long complianceGaps = all.stream()
                .filter(v -> !v.isIso27001Valid() || !v.isSoc2Valid() || (v.isPciAocRequired() && !v.isPciAocValid()) || !v.isDpaSigned())
                .count();
        long slaAlerts = all.stream()
                .filter(v -> v.getCertDaysLeft() <= 30 || v.isRenewalFlagged()
                        || (v.getLinkedExceptionCode() != null && !v.getLinkedExceptionCode().isBlank())
                        || v.getVendorStatus() == VendorStatus.AT_RISK)
                .count();
        int avgScore = total == 0 ? 0
                : (int) Math.round(all.stream().mapToInt(ThirdPartyVendor::getSecurityScore).average().orElse(0));

        long t1 = all.stream().filter(v -> v.getRiskTier() == RiskTier.TIER_1_CRITICAL).count();
        long t2 = all.stream().filter(v -> v.getRiskTier() == RiskTier.TIER_2_HIGH).count();
        long t3 = all.stream().filter(v -> v.getRiskTier() == RiskTier.TIER_3_MEDIUM).count();
        long t4 = all.stream().filter(v -> v.getRiskTier() == RiskTier.TIER_4_LOW).count();

        long dueDil = all.stream().filter(v -> v.getLifecycleStage() == TprmLifecycleStage.DUE_DILIGENCE).count();
        long activeMon = all.stream().filter(v -> v.getLifecycleStage() == TprmLifecycleStage.ACTIVE_MONITORING).count();
        long annualRev = all.stream().filter(v -> v.getLifecycleStage() == TprmLifecycleStage.ANNUAL_REVIEW).count();
        long offboard = all.stream().filter(v -> v.getLifecycleStage() == TprmLifecycleStage.OFFBOARDING).count();

        long isoValid = all.stream().filter(ThirdPartyVendor::isIso27001Valid).count();
        long pciReq = all.stream().filter(ThirdPartyVendor::isPciAocRequired).count();
        long pciValid = all.stream().filter(v -> v.isPciAocRequired() && v.isPciAocValid()).count();
        long dpaSigned = all.stream().filter(ThirdPartyVendor::isDpaSigned).count();
        long socOrIso = all.stream().filter(v -> v.isSoc2Valid() && v.isIso27001Valid()).count();

        List<PostureMetric> posture = List.of(
                new PostureMetric("ISO 27001:2022 A.5.19-A.5.22 Sup Controls", pct(isoValid, total)),
                new PostureMetric("PCI-DSS v4.0 Req 12.8 TPSP Management", pciReq == 0 ? 100 : pct(pciValid, pciReq)),
                new PostureMetric("Signed DPA & Security Addenda", pct(dpaSigned, total)),
                new PostureMetric("Valid SOC 2 Type II / ISO 27001 Certs", pct(socOrIso, total)));

        List<VendorAlert> alerts = buildAlerts(all);

        return new VendorOverviewResponse(
                total, underReviewOrOnboarding, critHigh, assessDue, complianceGaps, slaAlerts, avgScore,
                t1, t2, t3, t4, dueDil, activeMon, annualRev, offboard, posture, alerts);
    }

    @Transactional
    public VendorPageResponse listVendors(
            String search,
            VendorStatus status,
            String framework,
            RiskTier tier,
            VendorCategory category,
            int page,
            int size) {
        ensureSeeded();
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        String q = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        String fw = framework == null ? "" : framework.trim().toUpperCase(Locale.ROOT);

        List<ThirdPartyVendor> filtered = repo.findAllByOrderByVendorCodeAsc().stream()
                .filter(v -> status == null || v.getVendorStatus() == status)
                .filter(v -> tier == null || v.getRiskTier() == tier)
                .filter(v -> category == null || v.getCategory() == category)
                .filter(v -> matchesFramework(v, fw))
                .filter(v -> q.isEmpty() || matchesSearch(v, q))
                .toList();

        long totalElements = filtered.size();
        int totalPages = totalElements == 0 ? 1 : (int) Math.ceil(totalElements / (double) safeSize);
        int from = Math.min(safePage * safeSize, filtered.size());
        int to = Math.min(from + safeSize, filtered.size());

        return new VendorPageResponse(
                filtered.subList(from, to).stream().map(this::toResponse).toList(),
                safePage, safeSize, totalElements, totalPages);
    }

    @Transactional
    public VendorResponse getVendor(Long id) {
        ensureSeeded();
        return toResponse(findVendor(id));
    }

    @Transactional
    public VendorResponse onboardVendor(Long actorId, VendorCreateRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        ThirdPartyVendor v = new ThirdPartyVendor();
        v.setVendorCode(nextVendorCode());
        v.setLegalName(req.legalName().trim());
        v.setCategory(req.category());
        v.setRiskTier(req.riskTier());
        v.setBusinessService(req.businessService() == null ? "" : req.businessService().trim());
        v.setOwner(req.owner().trim());
        v.setVendorStatus(VendorStatus.UNDER_REVIEW);
        v.setLifecycleStage(TprmLifecycleStage.DUE_DILIGENCE);
        v.setSecurityScore(computeInitialScore(req));
        String fw = req.applicableFramework() == null || req.applicableFramework().isBlank() ? "BOTH" : req.applicableFramework().trim().toUpperCase(Locale.ROOT);
        v.setApplicableFramework(fw);
        v.setBreachSlaHours(req.breachSlaHours() == null ? 48 : req.breachSlaHours());
        v.setUptimeSla("99.9%");
        v.setContractExpiryDate(LocalDate.now(ZoneOffset.UTC).plusYears(1));
        v.setCertDaysLeft(365);
        v.setIso27001Valid(req.iso27001Valid());
        v.setSoc2Valid(req.soc2Valid());
        v.setPciAocRequired(fw.contains("PCI") || fw.equals("BOTH"));
        v.setPciAocValid(req.pciAocValid());
        v.setDpaSigned(req.dpaSigned());
        v.setAssessmentType("SIG Core Onboarding");
        v.setAssessmentCompletionPct(25);
        v.setOpenFindings(0);
        v.setAssessmentStatus(AssessmentStatus.IN_PROGRESS);
        v.setAssessmentUpdatedDate(LocalDate.now(ZoneOffset.UTC));
        v.setSubProcessors(req.subProcessors() == null ? "" : req.subProcessors().trim());
        v.setLinkedControls(fw.contains("PCI") || fw.equals("BOTH") ? "ISO-A.5.19,PCI-Req-12.8" : "ISO-A.5.19");

        ThirdPartyVendor saved = repo.save(v);
        activity.record(actor, ActivityService.VENDOR_TPRM_UPDATED,
                "Onboarded vendor " + saved.getVendorCode(), saved.getLegalName());
        return toResponse(saved);
    }

    @Transactional
    public VendorResponse updateVendor(Long actorId, Long id, VendorUpdateRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        ThirdPartyVendor v = findVendor(id);
        if (req.legalName() != null && !req.legalName().isBlank()) v.setLegalName(req.legalName().trim());
        if (req.category() != null) v.setCategory(req.category());
        if (req.riskTier() != null) v.setRiskTier(req.riskTier());
        if (req.vendorStatus() != null) v.setVendorStatus(req.vendorStatus());
        if (req.securityScore() != null) v.setSecurityScore(req.securityScore());
        if (req.businessService() != null) v.setBusinessService(req.businessService().trim());
        if (req.owner() != null && !req.owner().isBlank()) v.setOwner(req.owner().trim());
        if (req.subProcessors() != null) v.setSubProcessors(req.subProcessors().trim());

        ThirdPartyVendor saved = repo.save(v);
        activity.record(actor, ActivityService.VENDOR_TPRM_UPDATED,
                "Updated vendor " + saved.getVendorCode(), saved.getLegalName());
        return toResponse(saved);
    }

    @Transactional
    public void deleteVendor(Long actorId, Long id) {
        ensureSeeded();
        User actor = loadActor(actorId);
        ThirdPartyVendor v = findVendor(id);
        String code = v.getVendorCode();
        String name = v.getLegalName();
        repo.delete(v);
        activity.record(actor, ActivityService.VENDOR_TPRM_UPDATED, "Deleted vendor " + code, name);
    }

    @Transactional
    public VendorResponse updateStage(Long actorId, Long id, StageUpdateRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        ThirdPartyVendor v = findVendor(id);
        v.setLifecycleStage(req.stage());
        if (req.stage() == TprmLifecycleStage.ACTIVE_MONITORING && v.getVendorStatus() == VendorStatus.UNDER_REVIEW) {
            v.setVendorStatus(VendorStatus.ACTIVE);
        } else if (req.stage() == TprmLifecycleStage.OFFBOARDING) {
            v.setVendorStatus(VendorStatus.OFFBOARDING);
        }
        ThirdPartyVendor saved = repo.save(v);
        activity.record(actor, ActivityService.VENDOR_TPRM_UPDATED,
                "Updated " + saved.getVendorCode() + " TPRM lifecycle stage to " + req.stage().getLabel(),
                saved.getLegalName());
        return toResponse(saved);
    }

    @Transactional
    public VendorResponse updateArtifacts(Long actorId, Long id, ArtifactsUpdateRequest req) {
        ensureSeeded();
        User actor = loadActor(actorId);
        ThirdPartyVendor v = findVendor(id);
        if (req.iso27001Valid() != null) v.setIso27001Valid(req.iso27001Valid());
        if (req.soc2Valid() != null) v.setSoc2Valid(req.soc2Valid());
        if (req.pciAocValid() != null) v.setPciAocValid(req.pciAocValid());
        if (req.dpaSigned() != null) v.setDpaSigned(req.dpaSigned());
        ThirdPartyVendor saved = repo.save(v);
        activity.record(actor, ActivityService.VENDOR_TPRM_UPDATED,
                "Updated assurance artifacts for " + saved.getVendorCode(), saved.getLegalName());
        return toResponse(saved);
    }

    @Transactional
    public VendorResponse escalateToRisk(Long actorId, Long id) {
        ensureSeeded();
        User actor = loadActor(actorId);
        ThirdPartyVendor v = findVendor(id);
        if (v.getLinkedRiskCode() == null || v.getLinkedRiskCode().isBlank()) {
            v.setLinkedRiskCode(nextCode("RSK", repo.findAllByOrderByVendorCodeAsc().stream().map(ThirdPartyVendor::getLinkedRiskCode).toList(), 20));
        }
        ThirdPartyVendor saved = repo.save(v);
        activity.record(actor, ActivityService.VENDOR_TPRM_UPDATED,
                "Escalated " + saved.getVendorCode() + " to Risk Register (" + saved.getLinkedRiskCode() + ")",
                saved.getLegalName());
        return toResponse(saved);
    }

    @Transactional
    public VendorResponse openRemediationCap(Long actorId, Long id) {
        ensureSeeded();
        User actor = loadActor(actorId);
        ThirdPartyVendor v = findVendor(id);
        if (v.getLinkedCapCode() == null || v.getLinkedCapCode().isBlank()) {
            v.setLinkedCapCode(nextCode("CAP", repo.findAllByOrderByVendorCodeAsc().stream().map(ThirdPartyVendor::getLinkedCapCode).toList(), 15));
        }
        ThirdPartyVendor saved = repo.save(v);
        activity.record(actor, ActivityService.VENDOR_TPRM_UPDATED,
                "Opened Remediation CAP " + saved.getLinkedCapCode() + " for " + saved.getVendorCode(),
                saved.getLegalName());
        return toResponse(saved);
    }

    @Transactional
    public String generateVendorBriefMarkdown(Long id) {
        ensureSeeded();
        ThirdPartyVendor v = findVendor(id);
        StringBuilder md = new StringBuilder();
        md.append("# ").append(v.getVendorCode()).append(" — ").append(v.getLegalName()).append("\n\n");
        md.append("- **Category:** ").append(v.getCategory().getLabel()).append("\n");
        md.append("- **Business Service:** ").append(v.getBusinessService()).append("\n");
        md.append("- **Risk Tier:** ").append(v.getRiskTier().getLabel()).append("\n");
        md.append("- **Vendor Status:** ").append(v.getVendorStatus().getLabel()).append("\n");
        md.append("- **Lifecycle Stage:** ").append(v.getLifecycleStage().getLabel()).append("\n");
        md.append("- **Security Posture Score:** ").append(v.getSecurityScore()).append(" / 100\n");
        md.append("- **Owner:** ").append(v.getOwner()).append("\n");
        md.append("- **Contract Expiry:** ").append(v.getContractExpiryDate())
                .append(" (Breach SLA: ").append(v.getBreachSlaHours()).append("h | Uptime: ").append(v.getUptimeSla()).append(")\n\n");

        md.append("## Assurance Artifacts\n\n");
        md.append("- **ISO 27001 Cert:** ").append(v.isIso27001Valid() ? "Valid" : "Missing").append("\n");
        md.append("- **SOC 2 Type II:** ").append(v.isSoc2Valid() ? "Valid" : "Missing").append("\n");
        md.append("- **PCI-DSS v4.0 AoC:** ").append(!v.isPciAocRequired() ? "N/A" : (v.isPciAocValid() ? "Valid" : "Missing")).append("\n");
        md.append("- **Signed DPA & SLA:** ").append(v.isDpaSigned() ? "Signed" : "Missing").append("\n\n");

        md.append("## Fourth-Party Sub-Processors\n\n");
        md.append(String.join(", ", splitCsv(v.getSubProcessors()))).append("\n\n");

        md.append("## Linked GRC Ecosystem\n\n");
        md.append("- **Assets:** ").append(String.join(", ", splitCsv(v.getLinkedAssets()))).append("\n");
        md.append("- **Controls:** ").append(String.join(", ", splitCsv(v.getLinkedControls()))).append("\n");
        md.append("- **Risk:** ").append(blankToNone(v.getLinkedRiskCode())).append("\n");
        md.append("- **Waiver:** ").append(blankToNone(v.getLinkedExceptionCode())).append("\n");
        md.append("- **CAP:** ").append(blankToNone(v.getLinkedCapCode())).append("\n");
        return md.toString();
    }

    @Transactional
    public List<AssessmentRowResponse> listAssessments() {
        ensureSeeded();
        return repo.findAllByOrderByVendorCodeAsc().stream()
                .map(v -> new AssessmentRowResponse(
                        v.getId(), v.getVendorCode(), v.getLegalName(), v.getAssessmentType(),
                        v.getAssessmentCompletionPct(), v.getOpenFindings(),
                        v.getRiskTier(), v.getRiskTier().getLabel(),
                        v.getAssessmentStatus(), v.getAssessmentStatus().getLabel(),
                        v.getAssessmentUpdatedDate(), v.getRemindersSent()))
                .toList();
    }

    @Transactional
    public AssessmentRowResponse approveAssessment(Long actorId, Long id) {
        ensureSeeded();
        User actor = loadActor(actorId);
        ThirdPartyVendor v = findVendor(id);
        v.setAssessmentStatus(AssessmentStatus.COMPLETED);
        v.setAssessmentCompletionPct(100);
        v.setOpenFindings(0);
        v.setAssessmentUpdatedDate(LocalDate.now(ZoneOffset.UTC));
        ThirdPartyVendor saved = repo.save(v);
        activity.record(actor, ActivityService.VENDOR_TPRM_UPDATED,
                "Approved security assessment for " + saved.getVendorCode(), saved.getLegalName());
        return new AssessmentRowResponse(
                saved.getId(), saved.getVendorCode(), saved.getLegalName(), saved.getAssessmentType(),
                saved.getAssessmentCompletionPct(), saved.getOpenFindings(),
                saved.getRiskTier(), saved.getRiskTier().getLabel(),
                saved.getAssessmentStatus(), saved.getAssessmentStatus().getLabel(),
                saved.getAssessmentUpdatedDate(), saved.getRemindersSent());
    }

    @Transactional
    public ActionAckResponse sendAssessmentReminder(Long actorId, Long id) {
        ensureSeeded();
        User actor = loadActor(actorId);
        ThirdPartyVendor v = findVendor(id);
        v.setRemindersSent(v.getRemindersSent() + 1);
        repo.save(v);
        activity.record(actor, ActivityService.VENDOR_TPRM_UPDATED,
                "Sent assessment reminder to " + v.getVendorCode(), v.getLegalName());
        return new ActionAckResponse(v.getVendorCode(), "SEND_REMINDER", Instant.now(),
                "Questionnaire reminder sent to " + v.getLegalName() + " (total reminders: " + v.getRemindersSent() + ").");
    }

    @Transactional
    public List<ContractRowResponse> listContracts() {
        ensureSeeded();
        return repo.findAllByOrderByVendorCodeAsc().stream()
                .map(v -> new ContractRowResponse(
                        v.getId(), v.getVendorCode(), v.getLegalName(), v.getContractExpiryDate(),
                        v.isDpaSigned(), v.getBreachSlaHours(), v.getUptimeSla(),
                        v.isIso27001Valid(), v.isSoc2Valid(), v.isPciAocRequired(), v.isPciAocValid(),
                        v.isRenewalFlagged(),
                        v.isDpaSigned() && v.isIso27001Valid() && v.isSoc2Valid() && (!v.isPciAocRequired() || v.isPciAocValid())))
                .toList();
    }

    @Transactional
    public ActionAckResponse flagContractRenewal(Long actorId, Long id) {
        ensureSeeded();
        User actor = loadActor(actorId);
        ThirdPartyVendor v = findVendor(id);
        v.setRenewalFlagged(true);
        repo.save(v);
        activity.record(actor, ActivityService.VENDOR_TPRM_UPDATED,
                "Flagged renewal notice for " + v.getVendorCode(), v.getLegalName());
        return new ActionAckResponse(v.getVendorCode(), "FLAG_RENEWAL", Instant.now(),
                "Contract & artifact renewal notice queued for " + v.getLegalName() + ".");
    }

    @Transactional
    public TraceabilityTabResponse traceability() {
        ensureSeeded();
        List<ThirdPartyVendor> all = repo.findAllByOrderByVendorCodeAsc();
        Map<String, List<String>> subMap = new LinkedHashMap<>();
        for (ThirdPartyVendor v : all) {
            for (String sp : splitCsv(v.getSubProcessors())) {
                subMap.computeIfAbsent(sp, k -> new ArrayList<>())
                        .add(v.getVendorCode() + " " + shortName(v.getLegalName()));
            }
        }
        int total = all.size();
        List<ConcentrationNode> concentration = subMap.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue().size(), a.getValue().size()))
                .limit(6)
                .map(entry -> {
                    int cnt = entry.getValue().size();
                    int share = pct(cnt, total);
                    String level = share >= 30 ? "High Concentration" : (share >= 20 ? "Moderate Risk" : "Low Risk");
                    return new ConcentrationNode(entry.getKey(), level, cnt, share, entry.getValue());
                })
                .toList();

        List<TraceabilityRow> matrix = all.stream()
                .map(v -> new TraceabilityRow(
                        v.getId(), v.getVendorCode(), v.getLegalName(), v.getBusinessService(),
                        splitCsv(v.getLinkedAssets()), v.getLinkedRiskCode(), v.getLinkedExceptionCode(),
                        v.getLinkedCapCode(), splitCsv(v.getLinkedControls())))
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
        return new TraceabilityTabResponse(concentration, matrix, trail);
    }

    @Transactional
    public AiVendorScanResponse aiScan() {
        ensureSeeded();
        List<ThirdPartyVendor> all = repo.findAllByOrderByVendorCodeAsc();
        List<AiScanFinding> findings = new ArrayList<>();

        all.stream().filter(v -> v.getLinkedExceptionCode() != null && !v.getLinkedExceptionCode().isBlank())
                .findFirst()
                .ifPresent(v -> findings.add(new AiScanFinding(
                        "Critical SLA Waiver", "CRITICAL", v.getId(), v.getVendorCode(),
                        "[Critical SLA Waiver] " + v.getVendorCode() + " " + v.getLegalName(),
                        "Linked waiver " + v.getLinkedExceptionCode() + " expires in 7 days under PCI-DSS Req 12.8.2.",
                        "Auto-Create CAP")));

        all.stream().filter(v -> v.isPciAocRequired() && !v.isPciAocValid())
                .findFirst()
                .ifPresent(v -> findings.add(new AiScanFinding(
                        "Expiring PCI AoC", "HIGH", v.getId(), v.getVendorCode(),
                        "[Expiring PCI AoC] " + v.getVendorCode() + " " + v.getLegalName(),
                        "PCI-DSS v4.0 AoC expires in " + v.getCertDaysLeft() + " days for " + v.getBusinessService() + ".",
                        "Send Renewal Notice")));

        all.stream().filter(v -> v.getAssessmentStatus() == AssessmentStatus.OVERDUE)
                .findFirst()
                .ifPresent(v -> findings.add(new AiScanFinding(
                        "Overdue Assessment", "HIGH", v.getId(), v.getVendorCode(),
                        "[Overdue Assessment] " + v.getVendorCode() + " " + v.getLegalName(),
                        v.getAssessmentType() + " questionnaire overdue; compliance artifacts need verification.",
                        "Send Reminder")));

        findings.add(new AiScanFinding(
                "Fourth-Party Concentration", "MEDIUM", null, "AWS eu-central-1",
                "[Fourth-Party Concentration] AWS eu-central-1 & Cloudflare",
                "6 vendors depend on AWS eu-central-1 (50% of supply chain); review regional DR failover playbooks.",
                "View Map"));

        return new AiVendorScanResponse("AI Vendor Risk & Supply Chain Scan", findings);
    }

    @Transactional
    public String exportCsv() {
        ensureSeeded();
        StringBuilder sb = new StringBuilder();
        sb.append("Vendor ID,Legal Name,Category,Business Service,Owner,Risk Tier,Security Score,Status,Contract Expiry,ISO 27001,SOC 2,PCI AoC,Signed DPA,Sub-Processors\n");
        for (ThirdPartyVendor v : repo.findAllByOrderByVendorCodeAsc()) {
            sb.append(csv(v.getVendorCode())).append(',')
                    .append(csv(v.getLegalName())).append(',')
                    .append(csv(v.getCategory().getLabel())).append(',')
                    .append(csv(v.getBusinessService())).append(',')
                    .append(csv(v.getOwner())).append(',')
                    .append(csv(v.getRiskTier().getLabel())).append(',')
                    .append(v.getSecurityScore()).append("/100,")
                    .append(csv(v.getVendorStatus().getLabel())).append(',')
                    .append(v.getContractExpiryDate()).append(',')
                    .append(v.isIso27001Valid() ? "Valid" : "Missing").append(',')
                    .append(v.isSoc2Valid() ? "Valid" : "Missing").append(',')
                    .append(!v.isPciAocRequired() ? "N/A" : (v.isPciAocValid() ? "Valid" : "Missing")).append(',')
                    .append(v.isDpaSigned() ? "Signed" : "Missing").append(',')
                    .append(csv(v.getSubProcessors())).append('\n');
        }
        return sb.toString();
    }

    // --- Seed 12 vendors matching the 8 TRUVIA Third-Party Vendors screens ---

    private void ensureSeeded() {
        if (repo.count() > 0) {
            return;
        }
        seed("VND-001", "PayGate Processing Ltd", VendorCategory.PAYMENT_FINTECH, "Online Checkout & Payment", "GRC Manager",
                RiskTier.TIER_1_CRITICAL, VendorStatus.AT_RISK, TprmLifecycleStage.ANNUAL_REVIEW, 74, "BOTH", 24, "99.99%",
                LocalDate.of(2027, 3, 15), 22, true, true, true, true, true,
                "PCI-DSS TPSP Matrix", 85, 2, AssessmentStatus.IN_PROGRESS, LocalDate.of(2026, 12, 1),
                "AWS eu-central-1,Cloudflare", "API-Payment-Srv", "PCI-Req-12.8,ISO-A.5.19", "RSK-001", "EXC-001", "CAP-014");

        seed("VND-002", "CloudVault Storage Corp", VendorCategory.CLOUD_IAAS, "Cardholder Data Vault", "Cloud Security",
                RiskTier.TIER_1_CRITICAL, VendorStatus.UNDER_REVIEW, TprmLifecycleStage.ANNUAL_REVIEW, 78, "BOTH", 24, "99.95%",
                LocalDate.of(2027, 6, 30), 14, true, true, true, false, true,
                "SIG Core + PCI AoC", 90, 1, AssessmentStatus.IN_PROGRESS, LocalDate.of(2026, 12, 3),
                "AWS eu-central-1", "DB-CardVault", "PCI-Req-12.8,ISO-A.5.21", "RSK-005", "", "CAP-009");

        seed("VND-003", "AzureCore Enterprise Cloud", VendorCategory.CLOUD_IAAS, "Core Platform Hosting", "Cloud Eng",
                RiskTier.TIER_1_CRITICAL, VendorStatus.ACTIVE, TprmLifecycleStage.ACTIVE_MONITORING, 94, "BOTH", 24, "99.99%",
                LocalDate.of(2028, 1, 31), 210, true, true, true, true, true,
                "CAIQ v4 Cloud Audit", 100, 0, AssessmentStatus.COMPLETED, LocalDate.of(2026, 10, 18),
                "Microsoft Azure", "K8s-Prod-Cluster,Core-AD-DC01", "ISO-A.5.23,PCI-Req-12.8", "", "", "");

        seed("VND-004", "SentinelLog Cloud SIEM", VendorCategory.SECURITY_SOC, "Security Monitoring & SOC", "SOC Lead",
                RiskTier.TIER_2_HIGH, VendorStatus.AT_RISK, TprmLifecycleStage.ACTIVE_MONITORING, 72, "ISO_27001", 24, "99.9%",
                LocalDate.of(2027, 4, 20), 95, true, true, false, false, true,
                "ISO 27001 Supplier Audit", 70, 3, AssessmentStatus.OVERDUE, LocalDate.of(2026, 11, 12),
                "AWS eu-central-1,Cloudflare", "SIEM-Core-01", "ISO-A.5.21,ISO-A.8.15", "RSK-004", "", "CAP-011");

        seed("VND-005", "OmniMail Transactional Relay", VendorCategory.SAAS_OPS, "Customer Notifications", "IT Operations",
                RiskTier.TIER_3_MEDIUM, VendorStatus.ACTIVE, TprmLifecycleStage.ACTIVE_MONITORING, 86, "ISO_27001", 72, "99.9%",
                LocalDate.of(2027, 9, 1), 180, true, true, false, false, true,
                "SIG Lite Questionnaire", 100, 0, AssessmentStatus.COMPLETED, LocalDate.of(2026, 9, 20),
                "AWS eu-central-1", "Email-Gateway", "ISO-A.5.19", "", "", "");

        seed("VND-006", "SwiftKYC Identity API", VendorCategory.DATA_KYC, "Customer Onboarding & KYC", "Compliance Lead",
                RiskTier.TIER_2_HIGH, VendorStatus.UNDER_REVIEW, TprmLifecycleStage.ACTIVE_MONITORING, 69, "ISO_27001", 48, "99.9%",
                LocalDate.of(2027, 1, 5), 29, false, true, false, false, true,
                "SIG Core Annual Review", 45, 2, AssessmentStatus.OVERDUE, LocalDate.of(2026, 11, 5),
                "Cloudflare,Microsoft Azure", "KYC-Gateway-01", "ISO-A.5.22", "RSK-012", "", "");

        seed("VND-007", "ShieldEdge WAF & CDN", VendorCategory.SECURITY_SOC, "External Perimeter & Checkout", "NetSec Engineering",
                RiskTier.TIER_1_CRITICAL, VendorStatus.ACTIVE, TprmLifecycleStage.ACTIVE_MONITORING, 91, "BOTH", 24, "99.99%",
                LocalDate.of(2027, 11, 15), 240, true, true, true, true, true,
                "PCI-DSS TPSP Matrix", 100, 0, AssessmentStatus.COMPLETED, LocalDate.of(2026, 10, 28),
                "Cloudflare", "Edge-FW-01,Web-Gateway-02", "PCI-Req-12.8,ISO-A.5.21", "", "", "");

        seed("VND-008", "NetLink Fiber & MPLS Telecom", VendorCategory.IT_INFRA, "Branch & HQ Connectivity", "NetSec Engineering",
                RiskTier.TIER_2_HIGH, VendorStatus.ACTIVE, TprmLifecycleStage.ACTIVE_MONITORING, 84, "ISO_27001", 48, "99.95%",
                LocalDate.of(2027, 8, 12), 165, true, false, false, false, true,
                "ISO 27001 Supplier Audit", 100, 0, AssessmentStatus.COMPLETED, LocalDate.of(2026, 8, 14),
                "", "CDE-Core-Switch", "ISO-A.5.20", "", "", "");

        seed("VND-009", "PeopleSync HR & Payroll Cloud", VendorCategory.SAAS_OPS, "Corporate HRIS", "People Operations",
                RiskTier.TIER_2_HIGH, VendorStatus.ACTIVE, TprmLifecycleStage.ACTIVE_MONITORING, 88, "ISO_27001", 48, "99.9%",
                LocalDate.of(2027, 10, 1), 190, true, true, false, false, true,
                "SIG Core Annual Review", 100, 0, AssessmentStatus.COMPLETED, LocalDate.of(2026, 10, 2),
                "AWS eu-central-1", "HRIS-Workday", "ISO-A.5.19", "", "", "");

        seed("VND-010", "DevForge CI/CD Pipelines", VendorCategory.CLOUD_IAAS, "Software Supply Chain", "DevOps Lead",
                RiskTier.TIER_2_HIGH, VendorStatus.UNDER_REVIEW, TprmLifecycleStage.DUE_DILIGENCE, 76, "ISO_27001", 48, "99.9%",
                LocalDate.of(2027, 5, 15), 140, true, true, false, false, false,
                "SIG Core Onboarding", 60, 1, AssessmentStatus.IN_PROGRESS, LocalDate.of(2026, 12, 2),
                "Microsoft Azure", "CI-CD-Runner-01", "ISO-A.5.21,ISO-A.8.28", "RSK-011", "", "");

        seed("VND-011", "DocuTrust E-Signature", VendorCategory.LEGAL_COMPLIANCE, "Legal & Policy Attestation", "Legal & GRC",
                RiskTier.TIER_3_MEDIUM, VendorStatus.ACTIVE, TprmLifecycleStage.ACTIVE_MONITORING, 89, "ISO_27001", 48, "99.9%",
                LocalDate.of(2027, 9, 20), 205, true, true, false, false, true,
                "SIG Lite Annual Review", 100, 0, AssessmentStatus.COMPLETED, LocalDate.of(2026, 9, 15),
                "AWS eu-central-1", "GRC-Policy-Portal", "ISO-A.5.20", "", "", "");

        seed("VND-012", "MetroBackup Offsite Archive", VendorCategory.IT_INFRA, "Legacy Cold Backup", "IT Operations",
                RiskTier.TIER_4_LOW, VendorStatus.OFFBOARDING, TprmLifecycleStage.OFFBOARDING, 71, "ISO_27001", 72, "99.5%",
                LocalDate.of(2026, 12, 31), 24, false, true, false, false, true,
                "Offboarding Data Sanitization", 50, 1, AssessmentStatus.IN_PROGRESS, LocalDate.of(2026, 11, 20),
                "", "Backup-NAS-02", "ISO-A.5.22", "", "", "");
    }

    private void seed(
            String code, String name, VendorCategory cat, String svc, String owner,
            RiskTier tier, VendorStatus status, TprmLifecycleStage stage, int score, String fw, int slaH, String uptime,
            LocalDate expiry, int certDays, boolean iso, boolean soc2, boolean pciReq, boolean pciValid, boolean dpa,
            String assessType, int assessPct, int openFindings, AssessmentStatus assessStatus, LocalDate assessDate,
            String subProcs, String assets, String controls, String risk, String exc, String cap) {
        ThirdPartyVendor v = new ThirdPartyVendor();
        v.setVendorCode(code);
        v.setLegalName(name);
        v.setCategory(cat);
        v.setBusinessService(svc);
        v.setOwner(owner);
        v.setRiskTier(tier);
        v.setVendorStatus(status);
        v.setLifecycleStage(stage);
        v.setSecurityScore(score);
        v.setApplicableFramework(fw);
        v.setBreachSlaHours(slaH);
        v.setUptimeSla(uptime);
        v.setContractExpiryDate(expiry);
        v.setCertDaysLeft(certDays);
        v.setIso27001Valid(iso);
        v.setSoc2Valid(soc2);
        v.setPciAocRequired(pciReq);
        v.setPciAocValid(pciValid);
        v.setDpaSigned(dpa);
        v.setAssessmentType(assessType);
        v.setAssessmentCompletionPct(assessPct);
        v.setOpenFindings(openFindings);
        v.setAssessmentStatus(assessStatus);
        v.setAssessmentUpdatedDate(assessDate);
        v.setSubProcessors(subProcs);
        v.setLinkedAssets(assets);
        v.setLinkedControls(controls);
        v.setLinkedRiskCode(risk);
        v.setLinkedExceptionCode(exc);
        v.setLinkedCapCode(cap);
        repo.save(v);
    }

    // --- Helpers ---

    private ThirdPartyVendor findVendor(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Vendor not found"));
    }

    private User loadActor(Long actorId) {
        return actorId == null ? null : users.findById(actorId).orElse(null);
    }

    private List<VendorAlert> buildAlerts(List<ThirdPartyVendor> all) {
        List<VendorAlert> alerts = new ArrayList<>();
        all.stream().filter(v -> v.getLinkedExceptionCode() != null && !v.getLinkedExceptionCode().isBlank())
                .findFirst()
                .ifPresent(v -> alerts.add(new VendorAlert(
                        "SLA Waiver Expiring", "WARNING", v.getVendorCode(),
                        "[SLA Waiver Expiring] " + v.getVendorCode() + " " + v.getLegalName(),
                        "Linked to " + v.getLinkedExceptionCode() + " (expires in 7 days) | PCI-DSS Req 12.8.2")));

        all.stream().filter(v -> v.getVendorStatus() == VendorStatus.AT_RISK && v.getOpenFindings() >= 3)
                .findFirst()
                .ifPresent(v -> alerts.add(new VendorAlert(
                        "Supply Chain CVE", "CRITICAL", v.getVendorCode(),
                        "[Supply Chain CVE] " + v.getVendorCode() + " " + v.getLegalName(),
                        "Active advisory linked to CVE-2024-3888 | ISO A.5.21")));

        all.stream().filter(v -> v.getAssessmentStatus() == AssessmentStatus.OVERDUE)
                .skip(1)
                .findFirst()
                .or(() -> all.stream().filter(v -> v.getAssessmentStatus() == AssessmentStatus.OVERDUE).findFirst())
                .ifPresent(v -> alerts.add(new VendorAlert(
                        "Assessment Overdue", "INFO", v.getVendorCode(),
                        "[Assessment Overdue] " + v.getVendorCode() + " " + v.getLegalName(),
                        "Annual SIG Core questionnaire overdue by 12 days")));
        return alerts;
    }

    private VendorResponse toResponse(ThirdPartyVendor v) {
        return new VendorResponse(
                v.getId(), v.getVendorCode(), v.getLegalName(),
                v.getCategory(), v.getCategory().getLabel(), v.getBusinessService(), v.getOwner(),
                v.getRiskTier(), v.getRiskTier().getLabel(),
                v.getVendorStatus(), v.getVendorStatus().getLabel(),
                v.getLifecycleStage(), v.getLifecycleStage().getLabel(), v.getLifecycleStage().getStepOrder(),
                v.getSecurityScore(), v.getApplicableFramework(), v.getBreachSlaHours(), v.getUptimeSla(),
                v.getContractExpiryDate(), v.getCertDaysLeft(), v.isRenewalFlagged(),
                v.isIso27001Valid(), v.isSoc2Valid(), v.isPciAocRequired(), v.isPciAocValid(), v.isDpaSigned(),
                v.getAssessmentType(), v.getAssessmentCompletionPct(), v.getOpenFindings(),
                v.getAssessmentStatus(), v.getAssessmentStatus().getLabel(), v.getAssessmentUpdatedDate(),
                v.getRemindersSent(),
                splitCsv(v.getSubProcessors()), splitCsv(v.getLinkedAssets()), splitCsv(v.getLinkedControls()),
                v.getLinkedRiskCode(), v.getLinkedExceptionCode(), v.getLinkedCapCode());
    }

    private int computeInitialScore(VendorCreateRequest req) {
        int s = 60;
        if (req.iso27001Valid()) s += 10;
        if (req.soc2Valid()) s += 10;
        if (req.pciAocValid()) s += 10;
        if (req.dpaSigned()) s += 10;
        return Math.min(100, s);
    }

    private String nextVendorCode() {
        int max = repo.findAllByOrderByVendorCodeAsc().stream()
                .map(ThirdPartyVendor::getVendorCode)
                .mapToInt(this::extractTrailingInt)
                .max().orElse(0);
        return String.format("VND-%03d", max + 1);
    }

    private String nextCode(String prefix, List<String> existing, int floor) {
        int max = existing.stream().mapToInt(this::extractTrailingInt).max().orElse(floor);
        return String.format("%s-%03d", prefix, Math.max(floor, max) + 1);
    }

    private int extractTrailingInt(String code) {
        if (code == null) return 0;
        Matcher m = CODE_NUM_PATTERN.matcher(code);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    private boolean matchesFramework(ThirdPartyVendor v, String fw) {
        if (fw.isEmpty() || "ALL".equals(fw)) return true;
        if (fw.contains("PCI")) return v.isPciAocRequired() || "BOTH".equals(v.getApplicableFramework());
        if (fw.contains("ISO")) return true;
        return true;
    }

    private boolean matchesSearch(ThirdPartyVendor v, String q) {
        return contains(v.getVendorCode(), q)
                || contains(v.getLegalName(), q)
                || contains(v.getOwner(), q)
                || contains(v.getBusinessService(), q)
                || contains(v.getSubProcessors(), q);
    }

    private boolean contains(String v, String q) {
        return v != null && v.toLowerCase(Locale.ROOT).contains(q);
    }

    private String shortName(String full) {
        String[] parts = full.split("\\s+");
        return parts.length > 0 ? parts[0] : full;
    }

    private String blankToNone(String v) {
        return v == null || v.isBlank() ? "None" : v;
    }

    private List<String> splitCsv(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        return Arrays.stream(raw.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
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
