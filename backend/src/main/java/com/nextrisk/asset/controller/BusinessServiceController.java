package com.nextrisk.asset.controller;

import com.nextrisk.asset.AssetEnums.CriticalityTier;
import com.nextrisk.asset.AssetEnums.ServiceStatus;
import com.nextrisk.asset.dto.AssetDtos.BusinessServiceDetailResponse;
import com.nextrisk.asset.dto.AssetDtos.BusinessServiceRequest;
import com.nextrisk.asset.dto.AssetDtos.BusinessServiceResponse;
import com.nextrisk.asset.service.AssetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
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
 * Business Service Catalogue.
 * Read: Admin, CISO, GRC, SOC, Pentester, IT Manager, Exec Mgmt.
 * Write: Admin, CISO, GRC, IT Manager.
 */
@RestController
@RequestMapping("/api/business-services")
@Tag(name = "Assets & Business Services")
@SecurityRequirement(name = "bearerAuth")
public class BusinessServiceController {

    private final AssetService assets;

    public BusinessServiceController(AssetService assets) {
        this.assets = assets;
    }

    @GetMapping
    @PreAuthorize(AssetController.READ)
    @Operation(summary = "List business services with optional criticality, status and search filters")
    public List<BusinessServiceResponse> list(
            @RequestParam(required = false) CriticalityTier criticality,
            @RequestParam(required = false) ServiceStatus status,
            @RequestParam(required = false) String q) {
        return assets.listBusinessServices(criticality, status, q);
    }

    @GetMapping("/{id}")
    @PreAuthorize(AssetController.READ)
    @Operation(summary = "Get a business service with its supporting assets and dependencies")
    @ApiResponse(responseCode = "404", description = "Not found")
    public BusinessServiceDetailResponse get(@PathVariable long id) {
        return assets.getBusinessService(id);
    }

    @PostMapping
    @PreAuthorize(AssetController.WRITE)
    @Operation(summary = "Create a business service", description = "Auto-assigns a code like BS-001.")
    @ApiResponse(responseCode = "201", description = "Created")
    public ResponseEntity<BusinessServiceResponse> create(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody BusinessServiceRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(assets.createBusinessService(jwt.getSubject(), req));
    }

    @PutMapping("/{id}")
    @PreAuthorize(AssetController.WRITE)
    @Operation(summary = "Update a business service")
    public BusinessServiceResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
            @Valid @RequestBody BusinessServiceRequest req) {
        return assets.updateBusinessService(jwt.getSubject(), id, req);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(AssetController.WRITE)
    @Operation(summary = "Delete a business service")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        assets.deleteBusinessService(jwt.getSubject(), id);
        return ResponseEntity.noContent().build();
    }
}
