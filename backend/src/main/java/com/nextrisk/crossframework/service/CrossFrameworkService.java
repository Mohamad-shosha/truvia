package com.nextrisk.crossframework.service;

import com.nextrisk.activity.ActivityService;
import com.nextrisk.auth.entity.User;
import com.nextrisk.auth.repository.UserRepository;
import com.nextrisk.auth.service.AuthService;
import com.nextrisk.common.ApiException;
import com.nextrisk.crossframework.CrossFrameworkEnums.EquivalenceType;
import com.nextrisk.crossframework.CrossFrameworkEnums.EvidenceVerificationStatus;
import com.nextrisk.crossframework.CrossFrameworkEnums.FrameworkKey;
import com.nextrisk.crossframework.CrossFrameworkEnums.HarmonizationStatus;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.AiHarmonizerRequest;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.AiHarmonizerResponse;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.CascadeCorrelationRequest;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.CascadeCorrelationResponse;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.CascadeTabResponse;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.CrossFrameworkOverviewResponse;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.CrossWalkComparisonResponse;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.CrossWalkPairDto;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.FrameworkCoverageItem;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.HarmonizationAlertDto;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.SharedEvidenceRequest;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.SharedEvidenceResponse;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.UcmControlRequest;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.UcmControlResponse;
import com.nextrisk.crossframework.dto.CrossFrameworkDtos.UcmPageResponse;
import com.nextrisk.crossframework.entity.UcmCascadeCorrelation;
import com.nextrisk.crossframework.entity.UcmControl;
import com.nextrisk.crossframework.entity.UcmSharedEvidence;
import com.nextrisk.crossframework.repository.UcmCascadeCorrelationRepository;
import com.nextrisk.crossframework.repository.UcmControlRepository;
import com.nextrisk.crossframework.repository.UcmSharedEvidenceRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CrossFrameworkService {

    private final UcmControlRepository ucmRepo;
    private final UcmSharedEvidenceRepository evRepo;
    private final UcmCascadeCorrelationRepository cascadeRepo;
    private final UserRepository users;
    private final ActivityService activity;

    public CrossFrameworkService(
            UcmControlRepository ucmRepo,
            UcmSharedEvidenceRepository evRepo,
            UcmCascadeCorrelationRepository cascadeRepo,
            UserRepository users,
            ActivityService activity) {
        this.ucmRepo = ucmRepo;
        this.evRepo = evRepo;
        this.cascadeRepo = cascadeRepo;
        this.users = users;
        this.activity = activity;
    }

    // ─── Overview ──────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public CrossFrameworkOverviewResponse overview() {
        List<UcmControl> all = ucmRepo.findAllByOrderByIdAsc();
        List<UcmSharedEvidence> allEv = evRepo.findAllByOrderByEvidenceCodeAscIdAsc();
        List<UcmCascadeCorrelation> cascades = cascadeRepo.findAllByOrderByCreatedAtDescIdDesc();

        long ucmCount = all.size();
        long totalClauses = all.stream().mapToLong(UcmControl::mappedFrameworkCount).sum();

        double avgMultiplier = allEv.isEmpty()
                ? (ucmCount == 0 ? 0.0 : Math.round((totalClauses * 10.0) / ucmCount) / 10.0)
                : Math.round(allEv.stream().mapToDouble(e -> e.getReuseMultiplier().doubleValue()).average().orElse(0.0) * 10.0) / 10.0;
        int reuseEffPct = avgMultiplier <= 1.0 ? 0 : (int) Math.min(95, Math.round((1.0 - (1.0 / avgMultiplier)) * 100.0));
        long auditHoursSaved = Math.round(totalClauses * 14.0);
        long savingsUsd = auditHoursSaved * 120L;

        long harmonized = all.stream().filter(u -> u.getHarmonizationStatus() == HarmonizationStatus.HARMONIZED).count();
        long partialGap = all.stream().filter(u -> u.getHarmonizationStatus() == HarmonizationStatus.PARTIAL_GAP).count();
        long cascadingFail = all.stream().filter(u -> u.getHarmonizationStatus() == HarmonizationStatus.CASCADING_FAIL).count();
        long pendingVer = all.stream().filter(u -> u.getHarmonizationStatus() == HarmonizationStatus.PENDING_VERIFICATION).count();

        long exact = all.stream().filter(u -> u.getEquivalenceType() == EquivalenceType.EXACT_1_TO_1).count();
        long superset = all.stream().filter(u -> u.getEquivalenceType() == EquivalenceType.SUPERSET).count();
        long partialOv = all.stream().filter(u -> u.getEquivalenceType() == EquivalenceType.PARTIAL_OVERLAP).count();

        long isoPciBoth = all.stream()
                .filter(u -> hasText(u.getIso27001Clause()) && hasText(u.getPciDssReq()))
                .count();
        int isoPciOverlapPct = pct(isoPciBoth, ucmCount);

        List<FrameworkCoverageItem> fwCoverage = new ArrayList<>();
        for (FrameworkKey fw : FrameworkKey.values()) {
            List<UcmControl> mapped = all.stream().filter(u -> hasText(u.clauseFor(fw))).toList();
            long ok = mapped.stream().filter(u -> u.getHarmonizationStatus() == HarmonizationStatus.HARMONIZED).count();
            fwCoverage.add(new FrameworkCoverageItem(fw, fw.label(), mapped.size(), pct(ok, mapped.size())));
        }

        List<HarmonizationAlertDto> alerts = new ArrayList<>();
        for (UcmCascadeCorrelation c : cascades.stream().limit(2).toList()) {
            alerts.add(new HarmonizationAlertDto(
                    c.getSourceType().name(), "HIGH",
                    "[" + c.getSourceType().label() + " " + c.getFindingCode() + "] " + c.getUcmCode(),
                    c.getSourceTelemetry() + "; cascades to " + c.getCascadedViolations(),
                    c.getUcmCode()));
        }
        for (UcmControl u : all.stream().filter(x -> x.getHarmonizationStatus() == HarmonizationStatus.CASCADING_FAIL).limit(2).toList()) {
            alerts.add(new HarmonizationAlertDto(
                    "CASCADING_GAP", "CRITICAL",
                    "[Cascading Gap] " + u.getUcmCode() + " " + u.getTitle(),
                    u.getDeltaGapNote() != null ? u.getDeltaGapNote() : "Cascading non-compliance across mapped frameworks.",
                    u.getUcmCode()));
        }

        return new CrossFrameworkOverviewResponse(
                ucmCount, totalClauses, reuseEffPct, avgMultiplier,
                auditHoursSaved, savingsUsd, cascadingFail, isoPciOverlapPct, cascades.size(),
                harmonized, partialGap, cascadingFail, pendingVer,
                exact, pct(exact, ucmCount),
                superset, pct(superset, ucmCount),
                partialOv, pct(partialOv, ucmCount),
                fwCoverage, alerts);
    }

    // ─── Tab 1: Unified Cross-Walk Matrix (UCM CRUD) ───────────────────────────────

    @Transactional(readOnly = true)
    public UcmPageResponse listUcms(
            String q,
            HarmonizationStatus status,
            FrameworkKey framework,
            String domain,
            EquivalenceType equivalence,
            int page,
            int size) {
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        String dom = domain == null ? "" : domain.trim().toLowerCase(Locale.ROOT);

        List<UcmControl> filtered = ucmRepo.findAllByOrderByIdAsc().stream()
                .filter(u -> status == null || u.getHarmonizationStatus() == status)
                .filter(u -> framework == null || hasText(u.clauseFor(framework)))
                .filter(u -> dom.isEmpty() || u.getDomain().toLowerCase(Locale.ROOT).contains(dom))
                .filter(u -> equivalence == null || u.getEquivalenceType() == equivalence)
                .filter(u -> needle.isEmpty() || matchesSearch(u, needle))
                .toList();

        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        int total = filtered.size();
        int from = Math.min(safePage * safeSize, total);
        int to = Math.min(from + safeSize, total);
        List<UcmControlResponse> content = filtered.subList(from, to).stream().map(this::toUcmResponse).toList();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / safeSize);
        return new UcmPageResponse(content, safePage, safeSize, total, totalPages);
    }

    @Transactional(readOnly = true)
    public UcmControlResponse getUcm(long id) {
        return toUcmResponse(findUcm(id));
    }

    @Transactional
    public UcmControlResponse createUcm(String actorSubject, UcmControlRequest req) {
        User actor = findActor(actorSubject);
        Instant now = Instant.now();
        UcmControl u = new UcmControl();
        applyUcm(u, req);
        u.setCreatedAt(now);
        u.setUpdatedAt(now);
        UcmControl saved = ucmRepo.saveAndFlush(u);
        saved.setUcmCode(String.format("UCM-%03d", saved.getId()));
        saved = ucmRepo.save(saved);
        activity.record(actor, ActivityService.UCM_MAPPING_UPDATED,
                "Mapped Unified Control " + saved.getUcmCode(), saved.getTitle());
        return toUcmResponse(saved);
    }

    @Transactional
    public UcmControlResponse updateUcm(String actorSubject, long id, UcmControlRequest req) {
        UcmControl u = findUcm(id);
        User actor = findActor(actorSubject);
        applyUcm(u, req);
        u.setUpdatedAt(Instant.now());
        UcmControl saved = ucmRepo.save(u);
        activity.record(actor, ActivityService.UCM_MAPPING_UPDATED,
                "Updated Unified Control " + saved.getUcmCode(), saved.getTitle());
        return toUcmResponse(saved);
    }

    @Transactional
    public void deleteUcm(long id) {
        ucmRepo.delete(findUcm(id));
    }

    // ─── Tab 2: Framework-to-Framework Cross-Walk Comparator ───────────────────────

    @Transactional(readOnly = true)
    public CrossWalkComparisonResponse compareFrameworks(FrameworkKey source, FrameworkKey target) {
        FrameworkKey src = source == null ? FrameworkKey.ISO_27001 : source;
        FrameworkKey tgt = target == null ? FrameworkKey.PCI_DSS : target;
        List<UcmControl> all = ucmRepo.findAllByOrderByIdAsc();
        List<UcmControl> withSource = all.stream().filter(u -> hasText(u.clauseFor(src))).toList();
        List<UcmControl> pairs = withSource.stream().filter(u -> hasText(u.clauseFor(tgt))).toList();
        long deltaGaps = pairs.stream()
                .filter(u -> u.getHarmonizationStatus() != HarmonizationStatus.HARMONIZED)
                .count();
        int overlapPct = pct(pairs.size(), withSource.size());

        List<CrossWalkPairDto> rows = pairs.stream()
                .map(u -> new CrossWalkPairDto(
                        u.getId(), u.getUcmCode(), u.getTitle(),
                        u.clauseFor(src), u.clauseFor(tgt),
                        u.getEquivalenceType(), u.getEquivalenceType().label(),
                        u.getHarmonizationStatus(), u.getHarmonizationStatus().label(),
                        u.getDeltaGapNote()))
                .toList();

        return new CrossWalkComparisonResponse(
                src, src.label(), tgt, tgt.label(),
                overlapPct, pairs.size(), deltaGaps, rows);
    }

    // ─── Tab 3: Shared Evidence & Reuse Ledger ─────────────────────────────────────

    @Transactional(readOnly = true)
    public List<SharedEvidenceResponse> listSharedEvidence() {
        return evRepo.findAllByOrderByEvidenceCodeAscIdAsc().stream().map(this::toEvResponse).toList();
    }

    @Transactional
    public SharedEvidenceResponse createSharedEvidence(SharedEvidenceRequest req) {
        String code = req.evidenceCode().trim();
        if (evRepo.existsByEvidenceCodeIgnoreCase(code)) {
            throw new ApiException(HttpStatus.CONFLICT, "Evidence code '" + code + "' already exists");
        }
        Instant now = Instant.now();
        UcmSharedEvidence e = new UcmSharedEvidence();
        e.setEvidenceCode(code);
        e.setArtifactTitle(req.artifactTitle().trim());
        e.setLinkedUcms(req.linkedUcms().trim());
        e.setFrameworksSatisfied(req.frameworksSatisfied().trim());
        e.setReuseMultiplier(req.reuseMultiplier() != null ? req.reuseMultiplier() : new BigDecimal("5.0"));
        e.setOwner(req.owner().trim());
        e.setVerificationStatus(req.verificationStatus() != null
                ? req.verificationStatus() : EvidenceVerificationStatus.PENDING_VERIFICATION);
        e.setCreatedAt(now);
        e.setUpdatedAt(now);
        return toEvResponse(evRepo.save(e));
    }

    @Transactional
    public SharedEvidenceResponse verifyEvidence(String actorSubject, long id) {
        UcmSharedEvidence e = evRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Shared evidence record not found"));
        User actor = findActor(actorSubject);
        Instant now = Instant.now();
        e.setVerificationStatus(EvidenceVerificationStatus.VERIFIED);
        e.setVerifiedBy(actor != null ? actor.getFullName() : actorSubject);
        e.setVerifiedAt(now);
        e.setUpdatedAt(now);
        UcmSharedEvidence saved = evRepo.save(e);
        activity.record(actor, ActivityService.UCM_EVIDENCE_VERIFIED,
                "Verified " + saved.getEvidenceCode() + " (" + saved.getReuseMultiplier() + "x reuse)",
                saved.getArtifactTitle() + " across " + saved.getLinkedUcms());
        return toEvResponse(saved);
    }

    @Transactional
    public void deleteSharedEvidence(long id) {
        if (!evRepo.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Shared evidence record not found");
        }
        evRepo.deleteById(id);
    }

    // ─── Tab 4: PenTest, SOC & Risk Cascade Correlation ────────────────────────────

    @Transactional(readOnly = true)
    public CascadeTabResponse listCascades() {
        List<CascadeCorrelationResponse> items = cascadeRepo.findAllByOrderByCreatedAtDescIdDesc().stream()
                .map(this::toCascadeResponse)
                .toList();
        return new CascadeTabResponse(items, activity.recent(15));
    }

    @Transactional
    public CascadeCorrelationResponse createCascade(String actorSubject, CascadeCorrelationRequest req) {
        User actor = findActor(actorSubject);
        UcmCascadeCorrelation c = new UcmCascadeCorrelation();
        c.setFindingCode(req.findingCode().trim());
        c.setSourceType(req.sourceType());
        c.setSourceTelemetry(req.sourceTelemetry().trim());
        c.setUcmCode(req.ucmCode().trim());
        c.setCascadedViolations(req.cascadedViolations().trim());
        c.setRiskCode(trimOrNull(req.riskCode()));
        c.setCapCode(trimOrNull(req.capCode()));
        c.setCreatedAt(Instant.now());
        UcmCascadeCorrelation saved = cascadeRepo.save(c);
        activity.record(actor, ActivityService.UCM_MAPPING_UPDATED,
                saved.getFindingCode() + " correlated to " + saved.getUcmCode(),
                saved.getSourceTelemetry());
        return toCascadeResponse(saved);
    }

    @Transactional
    public void deleteCascade(long id) {
        if (!cascadeRepo.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Cascade correlation not found");
        }
        cascadeRepo.deleteById(id);
    }

    // ─── AI Control Harmonizer Modal ───────────────────────────────────────────────

    @Transactional(readOnly = true)
    public AiHarmonizerResponse analyzeOverlap(AiHarmonizerRequest req) {
        String query = ((req.knownGap() == null ? "" : req.knownGap()) + " "
                + (req.clauseText() == null ? "" : req.clauseText())).toLowerCase(Locale.ROOT).trim();
        Set<String> tokens = Arrays.stream(query.split("[^a-z0-9]+"))
                .filter(t -> t.length() >= 3)
                .collect(Collectors.toSet());

        List<UcmControl> all = ucmRepo.findAllByOrderByIdAsc();
        if (all.isEmpty()) {
            return new AiHarmonizerResponse(null, null, "No UCM records available yet", 0, 0, List.of(), null);
        }

        UcmControl best = all.get(0);
        int bestHits = -1;
        for (UcmControl u : all) {
            String hay = (u.getTitle() + " " + u.getDomain() + " " + safe(u.getIso27001Clause()) + " "
                    + safe(u.getPciDssReq()) + " " + safe(u.getNistCsfSubcat()) + " "
                    + safe(u.getSoc2Criteria()) + " " + safe(u.getCisV8Control()) + " "
                    + safe(u.getDeltaGapNote())).toLowerCase(Locale.ROOT);
            int hits = 0;
            for (String tok : tokens) {
                if (hay.contains(tok)) hits++;
            }
            if (hits > bestHits) {
                bestHits = hits;
                best = u;
            }
        }

        int confidence = tokens.isEmpty() ? 85 : Math.min(99, Math.max(72, 70 + bestHits * 7));
        int hoursSaved = Math.max(40, best.mappedFrameworkCount() * 28);
        List<String> clauses = new ArrayList<>();
        if (hasText(best.getIso27001Clause())) clauses.add(best.getIso27001Clause());
        if (hasText(best.getPciDssReq())) clauses.add(best.getPciDssReq());
        if (hasText(best.getNistCsfSubcat())) clauses.add(best.getNistCsfSubcat());
        if (hasText(best.getSoc2Criteria())) clauses.add(best.getSoc2Criteria());
        if (hasText(best.getCisV8Control())) clauses.add(best.getCisV8Control());

        return new AiHarmonizerResponse(
                best.getId(), best.getUcmCode(), best.getTitle(),
                confidence, hoursSaved, clauses, best.getPrimaryEvidenceCode());
    }

    // ─── CSV Export ────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public String exportCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append("UCM ID,Title,Domain,ISO 27001:2022,PCI-DSS v4.0,NIST CSF 2.0,SOC 2 Type II,CIS v8,Equivalence,Status,Primary Evidence\n");
        for (UcmControl u : ucmRepo.findAllByOrderByIdAsc()) {
            sb.append(csv(u.getUcmCode())).append(',')
                    .append(csv(u.getTitle())).append(',')
                    .append(csv(u.getDomain())).append(',')
                    .append(csv(u.getIso27001Clause())).append(',')
                    .append(csv(u.getPciDssReq())).append(',')
                    .append(csv(u.getNistCsfSubcat())).append(',')
                    .append(csv(u.getSoc2Criteria())).append(',')
                    .append(csv(u.getCisV8Control())).append(',')
                    .append(csv(u.getEquivalenceType().label())).append(',')
                    .append(csv(u.getHarmonizationStatus().label())).append(',')
                    .append(csv(u.getPrimaryEvidenceCode())).append('\n');
        }
        return sb.toString();
    }

    // ─── Helpers ───────────────────────────────────────────────────────────────────

    private void applyUcm(UcmControl u, UcmControlRequest req) {
        u.setTitle(req.title().trim());
        u.setDomain(req.domain().trim());
        u.setIso27001Clause(trimOrNull(req.iso27001Clause()));
        u.setPciDssReq(trimOrNull(req.pciDssReq()));
        u.setNistCsfSubcat(trimOrNull(req.nistCsfSubcat()));
        u.setSoc2Criteria(trimOrNull(req.soc2Criteria()));
        u.setCisV8Control(trimOrNull(req.cisV8Control()));
        u.setEquivalenceType(req.equivalenceType());
        u.setHarmonizationStatus(req.harmonizationStatus() != null
                ? req.harmonizationStatus() : HarmonizationStatus.HARMONIZED);
        u.setDeltaGapNote(trimOrNull(req.deltaGapNote()));
        u.setPrimaryEvidenceCode(trimOrNull(req.primaryEvidenceCode()));
    }

    private UcmControl findUcm(long id) {
        return ucmRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Unified Control (UCM) not found"));
    }

    private User findActor(String subject) {
        if (subject == null || subject.isBlank()) return null;
        try {
            return users.findById(AuthService.userIdFrom(subject)).orElse(null);
        } catch (RuntimeException ex) {
            return users.findByEmail(subject).orElse(null);
        }
    }

    private static boolean matchesSearch(UcmControl u, String needle) {
        return contains(u.getUcmCode(), needle) || contains(u.getTitle(), needle)
                || contains(u.getDomain(), needle) || contains(u.getIso27001Clause(), needle)
                || contains(u.getPciDssReq(), needle) || contains(u.getNistCsfSubcat(), needle)
                || contains(u.getSoc2Criteria(), needle) || contains(u.getCisV8Control(), needle)
                || contains(u.getPrimaryEvidenceCode(), needle);
    }

    private static boolean contains(String v, String needle) {
        return v != null && v.toLowerCase(Locale.ROOT).contains(needle);
    }

    private static boolean hasText(String v) { return v != null && !v.isBlank(); }
    private static String safe(String v) { return v == null ? "" : v; }
    private static int pct(long part, long total) { return total == 0 ? 0 : (int) Math.round(part * 100.0 / total); }
    private static String trimOrNull(String v) { return (v == null || v.trim().isEmpty()) ? null : v.trim(); }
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

    private UcmControlResponse toUcmResponse(UcmControl u) {
        return new UcmControlResponse(
                u.getId(), u.getUcmCode(), u.getTitle(), u.getDomain(),
                u.getIso27001Clause(), u.getPciDssReq(), u.getNistCsfSubcat(), u.getSoc2Criteria(), u.getCisV8Control(),
                u.getEquivalenceType(), u.getEquivalenceType().label(),
                u.getHarmonizationStatus(), u.getHarmonizationStatus().label(),
                u.getDeltaGapNote(), u.getPrimaryEvidenceCode(), u.mappedFrameworkCount(), u.getUpdatedAt());
    }

    private SharedEvidenceResponse toEvResponse(UcmSharedEvidence e) {
        return new SharedEvidenceResponse(
                e.getId(), e.getEvidenceCode(), e.getArtifactTitle(),
                splitCsv(e.getLinkedUcms()), splitCsv(e.getFrameworksSatisfied()),
                e.getReuseMultiplier(), e.getOwner(),
                e.getVerificationStatus(), e.getVerificationStatus().label(),
                e.getVerifiedBy(), e.getVerifiedAt(), e.getUpdatedAt());
    }

    private CascadeCorrelationResponse toCascadeResponse(UcmCascadeCorrelation c) {
        return new CascadeCorrelationResponse(
                c.getId(), c.getFindingCode(), c.getSourceType(), c.getSourceType().label(),
                c.getSourceTelemetry(), c.getUcmCode(), splitCsv(c.getCascadedViolations()),
                c.getRiskCode(), c.getCapCode(), c.getCreatedAt());
    }
}
