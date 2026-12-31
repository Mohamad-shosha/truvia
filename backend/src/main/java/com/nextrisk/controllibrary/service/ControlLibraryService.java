package com.nextrisk.controllibrary.service;

import com.nextrisk.activity.ActivityService;
import com.nextrisk.auth.entity.User;
import com.nextrisk.auth.repository.UserRepository;
import com.nextrisk.auth.service.AuthService;
import com.nextrisk.common.ApiException;
import com.nextrisk.controllibrary.ControlLibraryEnums.AnnexTheme;
import com.nextrisk.controllibrary.ControlLibraryEnums.ControlEffectiveness;
import com.nextrisk.controllibrary.ControlLibraryEnums.ControlType;
import com.nextrisk.controllibrary.ControlLibraryEnums.CybersecurityConcept;
import com.nextrisk.controllibrary.ControlLibraryEnums.EvidenceStatus;
import com.nextrisk.controllibrary.ControlLibraryEnums.EvidenceType;
import com.nextrisk.controllibrary.ControlLibraryEnums.ImplementationStatus;
import com.nextrisk.controllibrary.ControlLibraryEnums.JustificationReason;
import com.nextrisk.controllibrary.ControlLibraryEnums.SecurityDomain;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.AnnexControlDetailResponse;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.AnnexControlPageResponse;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.AnnexControlRequest;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.AnnexControlResponse;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.ApplicabilityToggleRequest;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.ApplicabilityToggleResponse;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.AttributeMatrixRow;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.ControlLibraryOverviewResponse;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.CrossFrameworkRow;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.EvidenceArtifactResponse;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.EvidenceAttachRequest;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.SoaPageResponse;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.SoaSummaryResponse;
import com.nextrisk.controllibrary.dto.ControlLibraryDtos.ThemeCardSummary;
import com.nextrisk.controllibrary.entity.AnnexControl;
import com.nextrisk.controllibrary.entity.ControlEvidenceArtifact;
import com.nextrisk.controllibrary.repository.AnnexControlRepository;
import com.nextrisk.controllibrary.repository.ControlEvidenceArtifactRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ControlLibraryService {

    private final AnnexControlRepository controls;
    private final ControlEvidenceArtifactRepository evidenceRepo;
    private final UserRepository users;
    private final ActivityService activity;

    public ControlLibraryService(
            AnnexControlRepository controls,
            ControlEvidenceArtifactRepository evidenceRepo,
            UserRepository users,
            ActivityService activity) {
        this.controls = controls;
        this.evidenceRepo = evidenceRepo;
        this.users = users;
        this.activity = activity;
    }

    // ─── Overview & SoA Summary ────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public ControlLibraryOverviewResponse overview() {
        List<AnnexControl> all = controls.findAllByOrderByControlCodeAscIdAsc();
        Map<Long, Long> evCounts = evidenceCountMap();
        long total = all.size();
        long applicable = all.stream().filter(AnnexControl::isApplicable).count();
        long excluded = total - applicable;
        long implemented = all.stream()
                .filter(c -> c.isApplicable() && c.getImplementationStatus() == ImplementationStatus.IMPLEMENTED)
                .count();
        long partial = all.stream()
                .filter(c -> c.isApplicable() && c.getImplementationStatus() == ImplementationStatus.PARTIAL)
                .count();
        long notImpl = all.stream()
                .filter(c -> c.isApplicable() && c.getImplementationStatus() == ImplementationStatus.NOT_IMPLEMENTED)
                .count();
        int readinessPct = applicable == 0 ? 0 : (int) Math.round(implemented * 100.0 / applicable);

        long controlsWithEv = all.stream().filter(c -> evCounts.getOrDefault(c.getId(), 0L) > 0).count();
        int evLinkedPct = total == 0 ? 0 : (int) Math.round(controlsWithEv * 100.0 / total);
        long totalArtifacts = evCounts.values().stream().mapToLong(Long::longValue).sum();

        List<ThemeCardSummary> themes = buildThemeSummaries(all);
        return new ControlLibraryOverviewResponse(
                total, implemented, readinessPct, partial, notImpl, excluded,
                evLinkedPct, totalArtifacts, themes);
    }

    @Transactional(readOnly = true)
    public SoaSummaryResponse soaSummary() {
        List<AnnexControl> all = controls.findAllByOrderByControlCodeAscIdAsc();
        long total = all.size();
        long applicable = all.stream().filter(AnnexControl::isApplicable).count();
        long excluded = total - applicable;
        long implemented = all.stream()
                .filter(c -> c.isApplicable() && c.getImplementationStatus() == ImplementationStatus.IMPLEMENTED)
                .count();
        int rate = applicable == 0 ? 0 : (int) Math.round(implemented * 100.0 / applicable);
        return new SoaSummaryResponse(
                applicable, total, excluded, rate,
                LocalDate.now(ZoneOffset.UTC),
                buildThemeSummaries(all));
    }

    // ─── Tab 1: Annex A Master Catalog ─────────────────────────────────────────────

    @Transactional(readOnly = true)
    public AnnexControlPageResponse listControls(
            String q,
            ImplementationStatus status,
            Boolean applicable,
            AnnexTheme theme,
            int page,
            int size) {
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        Map<Long, Long> evCounts = evidenceCountMap();
        List<AnnexControl> filtered = controls.findAllByOrderByControlCodeAscIdAsc().stream()
                .filter(c -> status == null || c.getImplementationStatus() == status)
                .filter(c -> applicable == null || c.isApplicable() == applicable)
                .filter(c -> theme == null || c.getTheme() == theme)
                .filter(c -> needle.isEmpty() || matchesSearch(c, needle))
                .toList();

        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        int total = filtered.size();
        int from = Math.min(safePage * safeSize, total);
        int to = Math.min(from + safeSize, total);
        List<AnnexControlResponse> content = filtered.subList(from, to).stream()
                .map(c -> toResponse(c, evCounts.getOrDefault(c.getId(), 0L)))
                .toList();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / safeSize);
        return new AnnexControlPageResponse(content, safePage, safeSize, total, totalPages);
    }

    @Transactional(readOnly = true)
    public AnnexControlDetailResponse getControlDetail(long id) {
        AnnexControl c = findControl(id);
        List<EvidenceArtifactResponse> ev = evidenceRepo.findByControlIdOrderByCreatedAtDescIdDesc(id).stream()
                .map(this::toEvidenceResponse)
                .toList();
        return new AnnexControlDetailResponse(toResponse(c, ev.size()), ev);
    }

    @Transactional
    public AnnexControlResponse createControl(String actorSubject, AnnexControlRequest req) {
        String code = req.controlCode().trim();
        if (controls.existsByControlCodeIgnoreCase(code)) {
            throw new ApiException(HttpStatus.CONFLICT, "Control ID '" + code + "' already exists");
        }
        User actor = findActor(actorSubject);
        Instant now = Instant.now();
        AnnexControl c = new AnnexControl();
        applyRequest(c, req, code);
        c.setCreatedAt(now);
        c.setUpdatedAt(now);
        if (c.getLastReviewedDate() == null) {
            c.setLastReviewedDate(LocalDate.now(ZoneOffset.UTC));
        }
        AnnexControl saved = controls.save(c);
        activity.record(actor, ActivityService.CONTROL_LIBRARY_UPDATED,
                "Added Annex A control " + saved.getControlCode(), saved.getTitle());
        return toResponse(saved, 0L);
    }

    @Transactional
    public AnnexControlResponse updateControl(String actorSubject, long id, AnnexControlRequest req) {
        AnnexControl c = findControl(id);
        String code = req.controlCode().trim();
        controls.findByControlCodeIgnoreCase(code).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new ApiException(HttpStatus.CONFLICT, "Control ID '" + code + "' already exists");
            }
        });
        User actor = findActor(actorSubject);
        applyRequest(c, req, code);
        c.setLastReviewedDate(req.lastReviewedDate() != null ? req.lastReviewedDate() : LocalDate.now(ZoneOffset.UTC));
        c.setUpdatedAt(Instant.now());
        AnnexControl saved = controls.save(c);
        activity.record(actor, ActivityService.CONTROL_LIBRARY_UPDATED,
                "Updated Annex A control " + saved.getControlCode(),
                saved.getTitle() + " (" + saved.getImplementationStatus().label() + ")");
        return toResponse(saved, evidenceRepo.findByControlIdOrderByCreatedAtDescIdDesc(id).size());
    }

    @Transactional
    public void deleteControl(long id) {
        controls.delete(findControl(id));
    }

    @Transactional
    public AnnexControlResponse createCapTask(String actorSubject, long id) {
        AnnexControl c = findControl(id);
        User actor = findActor(actorSubject);
        String cap = (c.getLinkedCapCode() != null && !c.getLinkedCapCode().isBlank())
                ? c.getLinkedCapCode()
                : String.format("CAP-%03d", c.getId());
        c.setLinkedCapCode(cap);
        c.setUpdatedAt(Instant.now());
        AnnexControl saved = controls.save(c);
        activity.record(actor, ActivityService.CONTROL_LIBRARY_UPDATED,
                "Created CAP task " + cap + " for " + saved.getControlCode(), saved.getTitle());
        return toResponse(saved, evidenceRepo.findByControlIdOrderByCreatedAtDescIdDesc(id).size());
    }

    // ─── Evidence Artifacts inside Control Details Modal ───────────────────────────

    @Transactional
    public EvidenceArtifactResponse attachEvidence(String actorSubject, long controlId, EvidenceAttachRequest req) {
        AnnexControl c = findControl(controlId);
        User actor = findActor(actorSubject);
        ControlEvidenceArtifact ev = new ControlEvidenceArtifact();
        ev.setControlId(c.getId());
        ev.setDocumentName(req.documentName().trim());
        ev.setEvidenceType(req.evidenceType() != null ? req.evidenceType() : EvidenceType.POLICY);
        ev.setStatus(req.status() != null ? req.status() : EvidenceStatus.VERIFIED);
        ev.setUploadedBy(actor != null ? actor.getFullName() : actorSubject);
        ev.setUploadedDate(LocalDate.now(ZoneOffset.UTC));
        ev.setCreatedAt(Instant.now());
        ControlEvidenceArtifact saved = evidenceRepo.save(ev);
        activity.record(actor, ActivityService.CONTROL_LIBRARY_UPDATED,
                "Attached evidence to " + c.getControlCode(), saved.getDocumentName());
        return toEvidenceResponse(saved);
    }

    @Transactional
    public void deleteEvidence(long evidenceId) {
        if (!evidenceRepo.existsById(evidenceId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Control evidence artifact not found");
        }
        evidenceRepo.deleteById(evidenceId);
    }

    // ─── Tab 2: Statement of Applicability (SoA) ───────────────────────────────────

    @Transactional(readOnly = true)
    public SoaPageResponse listSoa(String q, JustificationReason reason, int page, int size) {
        List<AnnexControl> all = controls.findAllByOrderByControlCodeAscIdAsc();
        Map<String, Long> reasonCounts = new LinkedHashMap<>();
        reasonCounts.put("ALL", (long) all.size());
        for (JustificationReason r : JustificationReason.values()) {
            reasonCounts.put(r.name(), all.stream().filter(c -> c.getJustificationReason() == r).count());
        }

        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        Map<Long, Long> evCounts = evidenceCountMap();
        List<AnnexControl> filtered = all.stream()
                .filter(c -> reason == null || c.getJustificationReason() == reason)
                .filter(c -> needle.isEmpty() || matchesSearch(c, needle))
                .toList();

        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        int total = filtered.size();
        int from = Math.min(safePage * safeSize, total);
        int to = Math.min(from + safeSize, total);
        List<AnnexControlResponse> content = filtered.subList(from, to).stream()
                .map(c -> toResponse(c, evCounts.getOrDefault(c.getId(), 0L)))
                .toList();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / safeSize);
        return new SoaPageResponse(all.size(), reasonCounts, content, safePage, safeSize, total, totalPages);
    }

    @Transactional
    public ApplicabilityToggleResponse toggleApplicability(String actorSubject, long id, ApplicabilityToggleRequest req) {
        AnnexControl c = findControl(id);
        User actor = findActor(actorSubject);
        c.setApplicable(req.applicable());
        if (req.justificationReason() != null) {
            c.setJustificationReason(req.justificationReason());
        } else if (!req.applicable()) {
            c.setJustificationReason(JustificationReason.NOT_APPLICABLE);
        }
        if (req.justificationNotes() != null) {
            c.setJustificationNotes(trimOrNull(req.justificationNotes()));
        }
        c.setLastReviewedDate(LocalDate.now(ZoneOffset.UTC));
        c.setUpdatedAt(Instant.now());
        AnnexControl saved = controls.save(c);
        activity.record(actor, ActivityService.CONTROL_LIBRARY_UPDATED,
                "Updated SoA applicability for " + saved.getControlCode(),
                saved.isApplicable() ? "Marked Applicable" : "Excluded (N/A)");

        List<AnnexControl> all = controls.findAll();
        long applicable = all.stream().filter(AnnexControl::isApplicable).count();
        long excluded = all.size() - applicable;
        long implemented = all.stream()
                .filter(x -> x.isApplicable() && x.getImplementationStatus() == ImplementationStatus.IMPLEMENTED)
                .count();
        int readinessPct = applicable == 0 ? 0 : (int) Math.round(implemented * 100.0 / applicable);
        long evCount = evidenceRepo.findByControlIdOrderByCreatedAtDescIdDesc(id).size();

        return new ApplicabilityToggleResponse(toResponse(saved, evCount), readinessPct, applicable, excluded);
    }

    // ─── Tab 3: Cross-Framework Mapping ────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<CrossFrameworkRow> listCrossFramework(String q, ImplementationStatus status) {
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        Map<Long, Long> evCounts = evidenceCountMap();
        return controls.findAllByOrderByControlCodeAscIdAsc().stream()
                .filter(c -> status == null || c.getImplementationStatus() == status)
                .filter(c -> needle.isEmpty() || matchesSearch(c, needle))
                .map(c -> new CrossFrameworkRow(
                        c.getId(),
                        c.getControlCode(),
                        c.getTitle(),
                        c.getPciDssMapping(),
                        c.getNistCsfMapping(),
                        evCounts.getOrDefault(c.getId(), 0L),
                        c.getImplementationStatus(),
                        c.getImplementationStatus().label()))
                .toList();
    }

    // ─── Tab 4: Control Attributes Matrix ──────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<AttributeMatrixRow> listAttributesMatrix(
            ControlType controlType,
            CybersecurityConcept concept,
            SecurityDomain domain,
            String q) {
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        return controls.findAllByOrderByControlCodeAscIdAsc().stream()
                .filter(c -> controlType == null || c.getControlType() == controlType)
                .filter(c -> concept == null || c.getCybersecurityConcept() == concept)
                .filter(c -> domain == null || c.getSecurityDomain() == domain)
                .filter(c -> needle.isEmpty() || matchesSearch(c, needle))
                .map(c -> new AttributeMatrixRow(
                        c.getId(),
                        c.getControlCode(),
                        c.getTitle(),
                        c.getControlType(),
                        c.getControlType().label(),
                        c.getInfosecProperties(),
                        c.getCybersecurityConcept(),
                        c.getCybersecurityConcept().label(),
                        c.getOperationalCapability(),
                        c.getSecurityDomain(),
                        c.getSecurityDomain().label()))
                .toList();
    }

    // ─── CSV Exports (Catalog + Full SoA) ──────────────────────────────────────────

    @Transactional(readOnly = true)
    public String exportCatalogCsv() {
        Map<Long, Long> evCounts = evidenceCountMap();
        StringBuilder sb = new StringBuilder();
        sb.append("Control ID,Title,Theme,Applicable,Status,Effectiveness,Owner,PCI-DSS Mapping,NIST CSF 2.0,Evidence Count,Last Reviewed\n");
        for (AnnexControl c : controls.findAllByOrderByControlCodeAscIdAsc()) {
            sb.append(csv(c.getControlCode())).append(',')
                    .append(csv(c.getTitle())).append(',')
                    .append(csv(c.getTheme().label())).append(',')
                    .append(c.isApplicable() ? "Applicable" : "Excluded").append(',')
                    .append(csv(c.getImplementationStatus().label())).append(',')
                    .append(csv(c.getEffectiveness().label())).append(',')
                    .append(csv(c.getOwner())).append(',')
                    .append(csv(c.getPciDssMapping())).append(',')
                    .append(csv(c.getNistCsfMapping())).append(',')
                    .append(evCounts.getOrDefault(c.getId(), 0L)).append(',')
                    .append(c.getLastReviewedDate() == null ? "" : c.getLastReviewedDate()).append('\n');
        }
        return sb.toString();
    }

    @Transactional(readOnly = true)
    public String exportSoaCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append("Control ID,Control Title,Theme,Applicable (YES/NO),Justification Reason,Justification Notes,Implementation Status,Last Reviewed\n");
        for (AnnexControl c : controls.findAllByOrderByControlCodeAscIdAsc()) {
            sb.append(csv(c.getControlCode())).append(',')
                    .append(csv(c.getTitle())).append(',')
                    .append(csv(c.getTheme().label())).append(',')
                    .append(c.isApplicable() ? "YES" : "NO").append(',')
                    .append(csv(c.getJustificationReason().label())).append(',')
                    .append(csv(c.getJustificationNotes())).append(',')
                    .append(csv(c.getImplementationStatus().label())).append(',')
                    .append(c.getLastReviewedDate() == null ? "" : c.getLastReviewedDate()).append('\n');
        }
        return sb.toString();
    }

    // ─── Helpers ───────────────────────────────────────────────────────────────────

    private void applyRequest(AnnexControl c, AnnexControlRequest req, String code) {
        c.setControlCode(code);
        c.setTitle(req.title().trim());
        c.setTheme(req.theme());
        c.setDescriptionGuidance(trimOrNull(req.descriptionGuidance()));
        c.setApplicable(req.applicable() == null || req.applicable());
        c.setJustificationReason(req.justificationReason() != null
                ? req.justificationReason() : JustificationReason.REGULATORY);
        c.setJustificationNotes(trimOrNull(req.justificationNotes()));
        c.setImplementationStatus(req.implementationStatus() != null
                ? req.implementationStatus() : ImplementationStatus.IMPLEMENTED);
        c.setEffectiveness(req.effectiveness() != null
                ? req.effectiveness() : ControlEffectiveness.EFFECTIVE);
        c.setOwner(trimOrNull(req.owner()));
        c.setLinkedRisks(trimOrNull(req.linkedRisks()));
        c.setLinkedAssets(trimOrNull(req.linkedAssets()));
        c.setPciDssMapping(trimOrNull(req.pciDssMapping()));
        c.setNistCsfMapping(trimOrNull(req.nistCsfMapping()));
        c.setControlType(req.controlType() != null ? req.controlType() : ControlType.PREVENTIVE);
        c.setInfosecProperties(req.infosecProperties() != null && !req.infosecProperties().isBlank()
                ? req.infosecProperties().trim() : "C, I, A");
        c.setCybersecurityConcept(req.cybersecurityConcept() != null
                ? req.cybersecurityConcept() : CybersecurityConcept.PROTECT);
        c.setOperationalCapability(req.operationalCapability() != null && !req.operationalCapability().isBlank()
                ? req.operationalCapability().trim() : "Governance");
        c.setSecurityDomain(req.securityDomain() != null
                ? req.securityDomain() : SecurityDomain.GOVERNANCE_ECOSYSTEM);
        c.setLinkedCapCode(trimOrNull(req.linkedCapCode()));
        if (req.lastReviewedDate() != null) {
            c.setLastReviewedDate(req.lastReviewedDate());
        }
    }

    private List<ThemeCardSummary> buildThemeSummaries(List<AnnexControl> all) {
        List<ThemeCardSummary> list = new ArrayList<>();
        for (AnnexTheme t : AnnexTheme.values()) {
            List<AnnexControl> subset = all.stream().filter(c -> c.getTheme() == t).toList();
            long applicable = subset.stream().filter(AnnexControl::isApplicable).count();
            long excluded = subset.size() - applicable;
            long impl = subset.stream()
                    .filter(c -> c.isApplicable() && c.getImplementationStatus() == ImplementationStatus.IMPLEMENTED)
                    .count();
            int pct = applicable == 0 ? 0 : (int) Math.round(impl * 100.0 / applicable);
            list.add(new ThemeCardSummary(t, t.code(), t.label(), t.isoTotalControls(),
                    subset.size(), applicable, impl, excluded, pct));
        }
        return list;
    }

    private AnnexControl findControl(long id) {
        return controls.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Annex A control not found"));
    }

    private Map<Long, Long> evidenceCountMap() {
        Map<Long, Long> counts = new HashMap<>();
        for (ControlEvidenceArtifact e : evidenceRepo.findAll()) {
            counts.merge(e.getControlId(), 1L, Long::sum);
        }
        return counts;
    }

    private User findActor(String subject) {
        if (subject == null || subject.isBlank()) return null;
        try {
            return users.findById(AuthService.userIdFrom(subject)).orElse(null);
        } catch (RuntimeException ex) {
            return users.findByEmail(subject).orElse(null);
        }
    }

    private static boolean matchesSearch(AnnexControl c, String needle) {
        return contains(c.getControlCode(), needle) || contains(c.getTitle(), needle)
                || contains(c.getOwner(), needle) || contains(c.getPciDssMapping(), needle)
                || contains(c.getNistCsfMapping(), needle) || contains(c.getLinkedAssets(), needle)
                || contains(c.getLinkedRisks(), needle) || contains(c.getJustificationNotes(), needle)
                || contains(c.getOperationalCapability(), needle);
    }

    private static boolean contains(String v, String needle) {
        return v != null && v.toLowerCase(Locale.ROOT).contains(needle);
    }

    private static List<String> splitCsv(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        return Arrays.stream(raw.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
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

    private AnnexControlResponse toResponse(AnnexControl c, long evCount) {
        return new AnnexControlResponse(
                c.getId(), c.getControlCode(), c.getTitle(),
                c.getTheme(), c.getTheme().code(), c.getTheme().label(),
                c.getDescriptionGuidance(), c.isApplicable(),
                c.getJustificationReason(), c.getJustificationReason().label(), c.getJustificationNotes(),
                c.getImplementationStatus(), c.getImplementationStatus().label(),
                c.getEffectiveness(), c.getEffectiveness().label(),
                c.getOwner(), splitCsv(c.getLinkedRisks()), splitCsv(c.getLinkedAssets()),
                c.getPciDssMapping(), c.getNistCsfMapping(),
                c.getControlType(), c.getControlType().label(), c.getInfosecProperties(),
                c.getCybersecurityConcept(), c.getCybersecurityConcept().label(),
                c.getOperationalCapability(),
                c.getSecurityDomain(), c.getSecurityDomain().label(),
                c.getLinkedCapCode(), c.getLastReviewedDate(), evCount, c.getUpdatedAt());
    }

    private EvidenceArtifactResponse toEvidenceResponse(ControlEvidenceArtifact e) {
        return new EvidenceArtifactResponse(
                e.getId(), e.getControlId(), e.getDocumentName(),
                e.getEvidenceType(), e.getEvidenceType().label(),
                e.getStatus(), e.getStatus().label(),
                e.getUploadedBy(), e.getUploadedDate());
    }
}
