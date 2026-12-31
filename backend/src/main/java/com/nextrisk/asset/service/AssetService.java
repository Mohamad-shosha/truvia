package com.nextrisk.asset.service;

import com.nextrisk.activity.ActivityService;
import com.nextrisk.asset.AssetEnums.AssetEnvironment;
import com.nextrisk.asset.AssetEnums.AssetStatus;
import com.nextrisk.asset.AssetEnums.AssetType;
import com.nextrisk.asset.AssetEnums.CriticalityTier;
import com.nextrisk.asset.AssetEnums.CveSeverity;
import com.nextrisk.asset.AssetEnums.LifecycleStage;
import com.nextrisk.asset.AssetEnums.ServiceStatus;
import com.nextrisk.asset.dto.AssetDtos.AssetDetailResponse;
import com.nextrisk.asset.dto.AssetDtos.AssetGovernanceSummary;
import com.nextrisk.asset.dto.AssetDtos.AssetOverviewResponse;
import com.nextrisk.asset.dto.AssetDtos.AssetPageResponse;
import com.nextrisk.asset.dto.AssetDtos.AssetRequest;
import com.nextrisk.asset.dto.AssetDtos.AssetResponse;
import com.nextrisk.asset.dto.AssetDtos.BusinessServiceDetailResponse;
import com.nextrisk.asset.dto.AssetDtos.BusinessServiceRequest;
import com.nextrisk.asset.dto.AssetDtos.BusinessServiceResponse;
import com.nextrisk.asset.dto.AssetDtos.DependencyRequest;
import com.nextrisk.asset.dto.AssetDtos.DependencyResponse;
import com.nextrisk.asset.dto.AssetDtos.ExposureItemResponse;
import com.nextrisk.asset.dto.AssetDtos.GovernanceDetailResponse;
import com.nextrisk.asset.dto.AssetDtos.LifecycleStageSummary;
import com.nextrisk.asset.dto.AssetDtos.MetricRatio;
import com.nextrisk.asset.dto.AssetDtos.TypeDistribution;
import com.nextrisk.asset.entity.Asset;
import com.nextrisk.asset.entity.BusinessService;
import com.nextrisk.asset.entity.ServiceAssetDependency;
import com.nextrisk.asset.repository.AssetRepository;
import com.nextrisk.asset.repository.BusinessServiceRepository;
import com.nextrisk.asset.repository.ServiceAssetDependencyRepository;
import com.nextrisk.auth.entity.User;
import com.nextrisk.auth.repository.UserRepository;
import com.nextrisk.common.ApiException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AssetService {

    /** Quarterly GRC review window (90 days). */
    private static final Duration REVIEW_WINDOW = Duration.ofDays(90);
    private static final String POLICY_REFERENCE = "ISO-27001-A.8.1";

    private final AssetRepository assets;
    private final BusinessServiceRepository services;
    private final ServiceAssetDependencyRepository dependencies;
    private final UserRepository users;
    private final ActivityService activity;

    public AssetService(AssetRepository assets, BusinessServiceRepository services,
            ServiceAssetDependencyRepository dependencies, UserRepository users, ActivityService activity) {
        this.assets = assets;
        this.services = services;
        this.dependencies = dependencies;
        this.users = users;
        this.activity = activity;
    }

    // ---- Assets ----

    @Transactional(readOnly = true)
    public AssetPageResponse listAssets(String q, AssetType type, CriticalityTier criticality,
            AssetEnvironment environment, AssetStatus status, Long businessServiceId,
            Boolean internetFacing, Boolean unmanaged, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        Instant cutoff = Instant.now().minus(REVIEW_WINDOW);

        List<Asset> filtered = assets.findAllByOrderByIdAsc().stream()
                .filter(a -> type == null || a.getAssetType() == type)
                .filter(a -> criticality == null || a.getCriticality() == criticality)
                .filter(a -> environment == null || a.getEnvironment() == environment)
                .filter(a -> status == null || a.getStatus() == status)
                .filter(a -> businessServiceId == null
                        || (a.getBusinessService() != null && businessServiceId.equals(a.getBusinessService().getId())))
                .filter(a -> internetFacing == null || a.isInternetFacing() == internetFacing)
                .filter(a -> unmanaged == null || (!a.isManaged()) == unmanaged)
                .filter(a -> needle.isEmpty() || matchesAsset(a, needle))
                .toList();

        long total = filtered.size();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / safeSize);
        int from = Math.min(safePage * safeSize, filtered.size());
        int to = Math.min(from + safeSize, filtered.size());

        List<AssetResponse> content = filtered.subList(from, to).stream()
                .map(a -> AssetResponse.from(a, isReviewCurrent(a, cutoff)))
                .toList();

        return new AssetPageResponse(content, safePage, safeSize, total, totalPages);
    }

    @Transactional(readOnly = true)
    public AssetDetailResponse getAsset(long id) {
        Asset asset = findAsset(id);
        Instant cutoff = Instant.now().minus(REVIEW_WINDOW);
        List<DependencyResponse> deps = listDependencies(null, id, null);
        return new AssetDetailResponse(AssetResponse.from(asset, isReviewCurrent(asset, cutoff)), deps);
    }

    @Transactional
    public AssetResponse createAsset(String actorSubject, AssetRequest req) {
        User actor = actor(actorSubject);
        Instant now = Instant.now();
        Asset asset = new Asset(now);
        applyAsset(asset, req);
        asset.setCreatedBy(actor);
        assets.saveAndFlush(asset);
        asset.setCode(String.format("AST-%04d", 1000 + asset.getId()));
        activity.record(actor, ActivityService.ASSET_CREATED, asset.getCode() + " registered",
                asset.getName() + " · " + asset.getCriticality().label());
        return AssetResponse.from(asset, isReviewCurrent(asset, now.minus(REVIEW_WINDOW)));
    }

    @Transactional
    public AssetResponse updateAsset(String actorSubject, long id, AssetRequest req) {
        User actor = actor(actorSubject);
        Asset asset = findAsset(id);
        Instant now = Instant.now();
        applyAsset(asset, req);
        asset.setUpdatedAt(now);
        activity.record(actor, ActivityService.ASSET_UPDATED, asset.getCode() + " updated",
                asset.getName() + " · " + asset.getCriticality().label());
        return AssetResponse.from(asset, isReviewCurrent(asset, now.minus(REVIEW_WINDOW)));
    }

    @Transactional
    public AssetResponse attestAsset(String actorSubject, long id) {
        User actor = actor(actorSubject);
        Asset asset = findAsset(id);
        Instant now = Instant.now();
        asset.setLastReviewedAt(now);
        asset.setUpdatedAt(now);
        activity.record(actor, ActivityService.ASSET_UPDATED, asset.getCode() + " attested",
                asset.getName() + " inventory review attested");
        return AssetResponse.from(asset, true);
    }

    @Transactional
    public void deleteAsset(String actorSubject, long id) {
        User actor = actor(actorSubject);
        Asset asset = findAsset(id);
        String code = asset.getCode();
        String name = asset.getName();
        assets.delete(asset);
        activity.record(actor, ActivityService.ASSET_DELETED, code + " deleted", name);
    }

    // ---- Business Services ----

    @Transactional(readOnly = true)
    public List<BusinessServiceResponse> listBusinessServices(CriticalityTier criticality, ServiceStatus status, String q) {
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        Map<Long, Long> counts = assetCountsByService();
        return services.findAllByOrderByIdAsc().stream()
                .filter(bs -> criticality == null || bs.getCriticality() == criticality)
                .filter(bs -> status == null || bs.getStatus() == status)
                .filter(bs -> needle.isEmpty() || matchesService(bs, needle))
                .map(bs -> BusinessServiceResponse.from(bs, counts.getOrDefault(bs.getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public BusinessServiceDetailResponse getBusinessService(long id) {
        BusinessService bs = findService(id);
        Instant cutoff = Instant.now().minus(REVIEW_WINDOW);
        List<AssetResponse> supporting = assets.findByBusinessServiceIdOrderByIdAsc(id).stream()
                .map(a -> AssetResponse.from(a, isReviewCurrent(a, cutoff)))
                .toList();
        List<DependencyResponse> deps = listDependencies(id, null, null);
        return new BusinessServiceDetailResponse(
                BusinessServiceResponse.from(bs, supporting.size()), supporting, deps);
    }

    @Transactional
    public BusinessServiceResponse createBusinessService(String actorSubject, BusinessServiceRequest req) {
        User actor = actor(actorSubject);
        Instant now = Instant.now();
        BusinessService bs = new BusinessService(now);
        applyService(bs, req);
        bs.setCreatedBy(actor);
        services.saveAndFlush(bs);
        bs.setCode(String.format("BS-%03d", bs.getId()));
        activity.record(actor, ActivityService.BUSINESS_SERVICE_CREATED, bs.getCode() + " created",
                bs.getName() + " · " + bs.getCriticality().label());
        return BusinessServiceResponse.from(bs, 0);
    }

    @Transactional
    public BusinessServiceResponse updateBusinessService(String actorSubject, long id, BusinessServiceRequest req) {
        User actor = actor(actorSubject);
        BusinessService bs = findService(id);
        applyService(bs, req);
        bs.setUpdatedAt(Instant.now());
        long count = assets.countByBusinessServiceId(id);
        activity.record(actor, ActivityService.BUSINESS_SERVICE_UPDATED, bs.getCode() + " updated",
                bs.getName() + " · " + bs.getCriticality().label());
        return BusinessServiceResponse.from(bs, count);
    }

    @Transactional
    public void deleteBusinessService(String actorSubject, long id) {
        User actor = actor(actorSubject);
        BusinessService bs = findService(id);
        String code = bs.getCode();
        String name = bs.getName();
        services.delete(bs);
        activity.record(actor, ActivityService.BUSINESS_SERVICE_DELETED, code + " deleted", name);
    }

    // ---- Service Dependencies ----

    @Transactional(readOnly = true)
    public List<DependencyResponse> listDependencies(Long businessServiceId, Long assetId, CriticalityTier criticality) {
        List<ServiceAssetDependency> list;
        if (businessServiceId != null) {
            list = dependencies.findByBusinessServiceIdOrderByIdAsc(businessServiceId);
        } else if (assetId != null) {
            list = dependencies.findByAssetIdOrderByIdAsc(assetId);
        } else {
            list = dependencies.findAllByOrderByIdAsc();
        }
        List<DependencyResponse> result = new ArrayList<>();
        Set<String> formalPairs = new HashSet<>();
        for (ServiceAssetDependency d : list) {
            formalPairs.add(d.getBusinessService().getId() + ":" + d.getAsset().getId());
            if ((businessServiceId == null || businessServiceId.equals(d.getBusinessService().getId()))
                    && (assetId == null || assetId.equals(d.getAsset().getId()))
                    && (criticality == null || d.getCriticality() == criticality)) {
                result.add(DependencyResponse.from(d));
            }
        }

        // Also include assets linked via "Mapped Business Service" (assets.business_service_id)
        // when no explicit formal dependency record exists yet for that (service, asset) pair.
        List<Asset> mappedAssets;
        if (assetId != null) {
            mappedAssets = assets.findById(assetId).map(List::of).orElseGet(List::of);
        } else if (businessServiceId != null) {
            mappedAssets = assets.findByBusinessServiceIdOrderByIdAsc(businessServiceId);
        } else {
            mappedAssets = assets.findAllByOrderByIdAsc();
        }
        for (Asset a : mappedAssets) {
            BusinessService bs = a.getBusinessService();
            if (bs == null) {
                continue;
            }
            if (formalPairs.contains(bs.getId() + ":" + a.getId())) {
                continue;
            }
            if ((businessServiceId == null || businessServiceId.equals(bs.getId()))
                    && (assetId == null || assetId.equals(a.getId()))
                    && (criticality == null || a.getCriticality() == criticality)) {
                result.add(DependencyResponse.fromMappedAsset(a));
            }
        }
        return result;
    }

    @Transactional
    public DependencyResponse createDependency(String actorSubject, DependencyRequest req) {
        User actor = actor(actorSubject);
        BusinessService bs = findService(req.businessServiceId());
        Asset asset = findAsset(req.assetId());
        if (dependencies.existsByBusinessServiceIdAndAssetId(bs.getId(), asset.getId())) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "A dependency between " + bs.getCode() + " and " + asset.getCode() + " already exists");
        }
        ServiceAssetDependency dep = new ServiceAssetDependency(
                bs, asset, req.relationship().trim(), req.criticality(),
                Boolean.TRUE.equals(req.validated()), trimOrNull(req.notes()), actor, Instant.now());
        dependencies.saveAndFlush(dep);
        return DependencyResponse.from(dep);
    }

    @Transactional
    public void deleteDependency(long id) {
        ServiceAssetDependency dep = dependencies.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Dependency not found"));
        dependencies.delete(dep);
    }

    // ---- Overview, Exposure, Governance & CSV Export ----

    @Transactional(readOnly = true)
    public AssetOverviewResponse overview() {
        List<Asset> all = assets.findAllByOrderByIdAsc();
        long total = all.size();
        long critical = all.stream().filter(a -> a.getCriticality() == CriticalityTier.CRITICAL).count();
        long internetFacing = all.stream().filter(Asset::isInternetFacing).count();
        long unmanaged = all.stream().filter(a -> !a.isManaged()).count();
        long openCve = all.stream().filter(a -> a.getOpenCveCount() > 0).count();
        long servicesCount = services.count();

        List<TypeDistribution> distribution = new ArrayList<>();
        for (AssetType t : AssetType.values()) {
            long c = all.stream().filter(a -> a.getAssetType() == t).count();
            distribution.add(new TypeDistribution(t, t.label(), c, pct(c, total)));
        }

        Map<CriticalityTier, Long> byCriticality = new EnumMap<>(CriticalityTier.class);
        for (CriticalityTier tier : CriticalityTier.values()) {
            byCriticality.put(tier, all.stream().filter(a -> a.getCriticality() == tier).count());
        }

        return new AssetOverviewResponse(total, critical, internetFacing, unmanaged,
                servicesCount, openCve, distribution, byCriticality, buildGovernance(all));
    }

    @Transactional(readOnly = true)
    public List<ExposureItemResponse> listExposure(CriticalityTier priority, String q) {
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        return assets.findAllByOrderByIdAsc().stream()
                .map(this::toExposureItem)
                .filter(e -> priority == null || e.priority() == priority)
                .filter(e -> needle.isEmpty()
                        || e.assetName().toLowerCase(Locale.ROOT).contains(needle)
                        || (e.assetCode() != null && e.assetCode().toLowerCase(Locale.ROOT).contains(needle))
                        || e.technicalExposure().toLowerCase(Locale.ROOT).contains(needle)
                        || e.businessContext().toLowerCase(Locale.ROOT).contains(needle))
                .sorted(Comparator.comparingInt((ExposureItemResponse e) -> e.priority().rank()).reversed()
                        .thenComparing(Comparator.comparingInt(ExposureItemResponse::openCveCount).reversed())
                        .thenComparing(ExposureItemResponse::assetId))
                .toList();
    }

    @Transactional(readOnly = true)
    public GovernanceDetailResponse governance() {
        List<Asset> all = assets.findAllByOrderByIdAsc();
        List<LifecycleStageSummary> stages = new ArrayList<>();
        for (LifecycleStage stage : LifecycleStage.values()) {
            long count = all.stream().filter(a -> a.getLifecycleStage() == stage).count();
            stages.add(new LifecycleStageSummary(stage, stage.label(), stage.description(), count));
        }
        return new GovernanceDetailResponse(POLICY_REFERENCE, stages, buildGovernance(all));
    }

    @Transactional(readOnly = true)
    public String exportCsv() {
        StringBuilder sb = new StringBuilder(
                "Code,Name,Type,Category,Location,Business Service,Owner,Department,Status,Lifecycle Stage,"
                        + "Criticality,Valuation USD,Data Classification,Environment,Hostname/IP,Exposure,Managed,"
                        + "Open CVEs,Highest CVE Severity\n");
        for (Asset a : assets.findAllByOrderByIdAsc()) {
            sb.append(csv(a.getCode())).append(',')
                    .append(csv(a.getName())).append(',')
                    .append(csv(a.getAssetType().label())).append(',')
                    .append(csv(a.getCategory())).append(',')
                    .append(csv(a.getLocation())).append(',')
                    .append(csv(a.getBusinessService() == null ? "" : a.getBusinessService().getName())).append(',')
                    .append(csv(a.getOwner())).append(',')
                    .append(csv(a.getDepartment())).append(',')
                    .append(csv(a.getStatus().name())).append(',')
                    .append(csv(a.getLifecycleStage().label())).append(',')
                    .append(csv(a.getCriticality().label())).append(',')
                    .append(a.getValuationUsd() == null ? "" : a.getValuationUsd().toPlainString()).append(',')
                    .append(csv(a.getDataClassification() == null ? "" : a.getDataClassification().label())).append(',')
                    .append(csv(a.getEnvironment().name())).append(',')
                    .append(csv(a.getHostnameOrIp())).append(',')
                    .append(a.isInternetFacing() ? "Internet-facing" : "Internal Only").append(',')
                    .append(a.isManaged() ? "Managed" : "Unmanaged").append(',')
                    .append(a.getOpenCveCount()).append(',')
                    .append(a.getHighestCveSeverity() == null ? "NONE" : a.getHighestCveSeverity().name())
                    .append('\n');
        }
        return sb.toString();
    }

    // ---- Internal helpers ----

    private void applyAsset(Asset a, AssetRequest req) {
        a.setName(req.name().trim());
        a.setAssetType(req.assetType());
        a.setCategory(req.category().trim());
        a.setStatus(req.status() != null ? req.status() : AssetStatus.ACTIVE);
        a.setLifecycleStage(req.lifecycleStage() != null ? req.lifecycleStage() : defaultLifecycle(a.getStatus()));
        a.setOwner(trimOrNull(req.owner()));
        a.setDepartment(trimOrNull(req.department()));
        a.setLocation(trimOrNull(req.location()));
        a.setValuationUsd(req.valuationUsd());
        a.setCriticality(req.criticality());
        a.setBusinessService(req.businessServiceId() == null ? null : findService(req.businessServiceId()));
        a.setDataClassification(req.dataClassification());
        a.setEnvironment(req.environment());
        a.setHostnameOrIp(trimOrNull(req.hostnameOrIp()));
        a.setInternetFacing(Boolean.TRUE.equals(req.internetFacing()));
        a.setManaged(req.managed() == null || req.managed());
        a.setMonitoringTool(trimOrNull(req.monitoringTool()));
        a.setDescription(trimOrNull(req.description()));
        int cves = req.openCveCount() == null ? 0 : req.openCveCount();
        a.setOpenCveCount(cves);
        a.setHighestCveSeverity(cves == 0 ? CveSeverity.NONE
                : (req.highestCveSeverity() != null ? req.highestCveSeverity() : CveSeverity.MEDIUM));
        a.setExposureSummary(trimOrNull(req.exposureSummary()));
    }

    private void applyService(BusinessService bs, BusinessServiceRequest req) {
        bs.setName(req.name().trim());
        bs.setBusinessUnit(req.businessUnit().trim());
        bs.setOwner(req.owner().trim());
        bs.setCriticality(req.criticality());
        bs.setAvailabilityTarget(req.availabilityTarget().trim());
        bs.setStatus(req.status() != null ? req.status() : ServiceStatus.ACTIVE);
        bs.setDescription(trimOrNull(req.description()));
    }

    private AssetGovernanceSummary buildGovernance(List<Asset> all) {
        long total = all.size();
        Instant cutoff = Instant.now().minus(REVIEW_WINDOW);
        long owned = all.stream().filter(a -> a.getOwner() != null && !a.getOwner().isBlank()).count();
        long classified = all.stream().filter(a -> a.getDataClassification() != null).count();
        long reviewed = all.stream().filter(a -> isReviewCurrent(a, cutoff)).count();
        long mapped = all.stream().filter(a -> a.getBusinessService() != null).count();
        return new AssetGovernanceSummary(
                new MetricRatio(owned, total, pct(owned, total)),
                new MetricRatio(classified, total, pct(classified, total)),
                new MetricRatio(reviewed, total, pct(reviewed, total)),
                new MetricRatio(mapped, total, pct(mapped, total)));
    }

    private ExposureItemResponse toExposureItem(Asset a) {
        String finding = a.getExposureSummary() != null && !a.getExposureSummary().isBlank()
                ? a.getExposureSummary()
                : (a.getOpenCveCount() > 0 ? a.getOpenCveCount() + " open findings" : "No active CVEs");

        List<String> techParts = new ArrayList<>();
        techParts.add(a.isInternetFacing() ? "Internet-facing" : "Internal");
        if (a.getDataClassification() != null) {
            techParts.add(a.getDataClassification().label());
        }
        if (a.getOpenCveCount() > 0 && a.getHighestCveSeverity() != null && a.getHighestCveSeverity() != CveSeverity.NONE) {
            techParts.add(a.getHighestCveSeverity().name() + " CVE");
        } else if (!a.isManaged()) {
            techParts.add("Unmanaged");
        }
        String technicalExposure = String.join(" · ", techParts);

        String serviceName = a.getBusinessService() != null ? a.getBusinessService().getName() : "Unmapped";
        String businessContext = serviceName + " · " + a.getEnvironment().name();

        CriticalityTier priority = computeExposurePriority(a);
        return new ExposureItemResponse(a.getId(), a.getCode(), a.getName(), finding,
                technicalExposure, businessContext, priority,
                a.isInternetFacing(), a.getOpenCveCount(), a.getHighestCveSeverity());
    }

    private static CriticalityTier computeExposurePriority(Asset a) {
        int score = a.getCriticality().rank();
        if (a.isInternetFacing() && a.getOpenCveCount() > 0) {
            score = Math.max(score, 4);
        }
        if (a.getHighestCveSeverity() == CveSeverity.CRITICAL) {
            score = 4;
        } else if (a.getHighestCveSeverity() == CveSeverity.HIGH && score < 3) {
            score = 3;
        }
        return switch (score) {
            case 4 -> CriticalityTier.CRITICAL;
            case 3 -> CriticalityTier.HIGH;
            case 2 -> CriticalityTier.MEDIUM;
            default -> CriticalityTier.LOW;
        };
    }

    private static LifecycleStage defaultLifecycle(AssetStatus status) {
        return switch (status) {
            case PLANNED -> LifecycleStage.REQUESTED_PLANNED;
            case ACTIVE -> LifecycleStage.IN_SERVICE;
            case MAINTENANCE, UNDER_REVIEW -> LifecycleStage.UNDER_REVIEW_MAINTENANCE;
            case RETIRED -> LifecycleStage.RETIRED_DISPOSED;
        };
    }

    private Map<Long, Long> assetCountsByService() {
        Map<Long, Long> map = new HashMap<>();
        for (Asset a : assets.findAllByOrderByIdAsc()) {
            if (a.getBusinessService() != null) {
                map.merge(a.getBusinessService().getId(), 1L, Long::sum);
            }
        }
        return map;
    }

    private static boolean matchesAsset(Asset a, String needle) {
        return contains(a.getCode(), needle) || contains(a.getName(), needle)
                || contains(a.getOwner(), needle) || contains(a.getDepartment(), needle)
                || contains(a.getHostnameOrIp(), needle) || contains(a.getCategory(), needle)
                || contains(a.getLocation(), needle)
                || (a.getBusinessService() != null && contains(a.getBusinessService().getName(), needle));
    }

    private static boolean matchesService(BusinessService bs, String needle) {
        return contains(bs.getCode(), needle) || contains(bs.getName(), needle)
                || contains(bs.getBusinessUnit(), needle) || contains(bs.getOwner(), needle);
    }

    private static boolean contains(String field, String needle) {
        return field != null && field.toLowerCase(Locale.ROOT).contains(needle);
    }

    private static boolean isReviewCurrent(Asset a, Instant cutoff) {
        return a.getLastReviewedAt() != null && !a.getLastReviewedAt().isBefore(cutoff);
    }

    private static int pct(long part, long total) {
        return total == 0 ? 0 : (int) Math.round((part * 100.0) / total);
    }

    private Asset findAsset(long id) {
        return assets.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Asset not found"));
    }

    private BusinessService findService(long id) {
        return services.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Business service not found"));
    }

    private User actor(String subject) {
        try {
            return users.findById(Long.parseLong(subject)).orElse(null);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String trimOrNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    /** RFC-4180 CSV cell with formula-injection neutralization. */
    private static String csv(String value) {
        if (value == null) {
            return "";
        }
        String s = value;
        if (!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) {
            s = "'" + s;
        }
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
