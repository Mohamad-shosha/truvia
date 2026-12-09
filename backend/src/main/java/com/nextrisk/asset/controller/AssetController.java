package com.nextrisk.asset.controller;

import com.nextrisk.asset.AssetEnums.AssetEnvironment;
import com.nextrisk.asset.AssetEnums.AssetStatus;
import com.nextrisk.asset.AssetEnums.AssetType;
import com.nextrisk.asset.AssetEnums.CriticalityTier;
import com.nextrisk.asset.dto.AssetDtos.AssetDetailResponse;
import com.nextrisk.asset.dto.AssetDtos.AssetOverviewResponse;
import com.nextrisk.asset.dto.AssetDtos.AssetPageResponse;
import com.nextrisk.asset.dto.AssetDtos.AssetRequest;
import com.nextrisk.asset.dto.AssetDtos.AssetResponse;
import com.nextrisk.asset.dto.AssetDtos.DependencyRequest;
import com.nextrisk.asset.dto.AssetDtos.DependencyResponse;
import com.nextrisk.asset.dto.AssetDtos.ExposureItemResponse;
import com.nextrisk.asset.dto.AssetDtos.GovernanceDetailResponse;
import com.nextrisk.asset.service.AssetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Enterprise Asset Inventory, Dependencies, Exposure and Governance.
 * Read: Admin, CISO, GRC, SOC, Pentester, IT Manager, Exec Mgmt.
 * Write: Admin, CISO, GRC, IT Manager.
 */
@RestController
@RequestMapping("/api/assets")
@Tag(name = "Assets & Business Services")
@SecurityRequirement(name = "bearerAuth")
public class AssetController {

    static final String READ = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST', 'SOC_ANALYST', 'PENTESTER', 'IT_MANAGER', 'EXEC_MGMT')";
    static final String WRITE = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST', 'IT_MANAGER')";

    private final AssetService assets;

    public AssetController(AssetService assets) {
        this.assets = assets;
    }

    @GetMapping("/overview")
    @PreAuthorize(READ)
    @Operation(summary = "Asset inventory KPIs, distribution, criticality and governance metrics")
    public AssetOverviewResponse overview() {
        return assets.overview();
    }

    @GetMapping
    @PreAuthorize(READ)
    @Operation(summary = "List assets with filtering and pagination")
    public AssetPageResponse list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) AssetType type,
            @RequestParam(required = false) CriticalityTier criticality,
            @RequestParam(required = false) AssetEnvironment environment,
            @RequestParam(required = false) AssetStatus status,
            @RequestParam(required = false) Long businessServiceId,
            @RequestParam(required = false) Boolean internetFacing,
            @RequestParam(required = false) Boolean unmanaged,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return assets.listAssets(q, type, criticality, environment, status, businessServiceId,
                internetFacing, unmanaged, page, size);
    }

    @GetMapping("/{id}")
    @PreAuthorize(READ)
    @Operation(summary = "Get full asset details and linked service dependencies")
    @ApiResponse(responseCode = "404", description = "Not found")
    public AssetDetailResponse get(@PathVariable long id) {
        return assets.getAsset(id);
    }

    @PostMapping
    @PreAuthorize(WRITE)
    @Operation(summary = "Register a new enterprise asset", description = "Auto-assigns a code like AST-1001.")
    @ApiResponse(responseCode = "201", description = "Created")
    public ResponseEntity<AssetResponse> create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AssetRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(assets.createAsset(jwt.getSubject(), req));
    }

    @PutMapping("/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Update an existing asset")
    public AssetResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
            @Valid @RequestBody AssetRequest req) {
        return assets.updateAsset(jwt.getSubject(), id, req);
    }

    @PostMapping("/{id}/attest")
    @PreAuthorize(WRITE)
    @Operation(summary = "Attest / mark an asset inventory record as reviewed now")
    public AssetResponse attest(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return assets.attestAsset(jwt.getSubject(), id);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Delete an asset")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        assets.deleteAsset(jwt.getSubject(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/dependencies")
    @PreAuthorize(READ)
    @Operation(summary = "List formal business-service to asset dependencies")
    public List<DependencyResponse> listDependencies(
            @RequestParam(required = false) Long businessServiceId,
            @RequestParam(required = false) Long assetId,
            @RequestParam(required = false) CriticalityTier criticality) {
        return assets.listDependencies(businessServiceId, assetId, criticality);
    }

    @PostMapping("/dependencies")
    @PreAuthorize(WRITE)
    @Operation(summary = "Create a formal dependency between a business service and a supporting asset")
    @ApiResponse(responseCode = "201", description = "Created")
    @ApiResponse(responseCode = "409", description = "Dependency already exists")
    public ResponseEntity<DependencyResponse> createDependency(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody DependencyRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(assets.createDependency(jwt.getSubject(), req));
    }

    @DeleteMapping("/dependencies/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Remove a service-to-asset dependency")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> deleteDependency(@PathVariable long id) {
        assets.deleteDependency(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/exposure")
    @PreAuthorize(READ)
    @Operation(summary = "Asset Risk & Exposure overview ordered by business priority")
    public List<ExposureItemResponse> exposure(
            @RequestParam(required = false) CriticalityTier priority,
            @RequestParam(required = false) String q) {
        return assets.listExposure(priority, q);
    }

    @GetMapping("/governance")
    @PreAuthorize(READ)
    @Operation(summary = "Asset Lifecycle stages (ISO-27001-A.8.1) and governance completeness checklist")
    public GovernanceDetailResponse governance() {
        return assets.governance();
    }

    @GetMapping(value = "/export", produces = "text/csv")
    @PreAuthorize(READ)
    @Operation(summary = "Export enterprise asset inventory as CSV")
    public ResponseEntity<byte[]> export() {
        byte[] body = ("\uFEFF" + assets.exportCsv()).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"truvia-asset-inventory-" + LocalDate.now(ZoneOffset.UTC) + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }
}
