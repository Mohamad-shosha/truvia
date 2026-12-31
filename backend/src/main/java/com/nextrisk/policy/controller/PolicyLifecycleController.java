package com.nextrisk.policy.controller;

import com.nextrisk.auth.service.AuthService;
import com.nextrisk.policy.PolicyEnums.LifecycleStage;
import com.nextrisk.policy.PolicyEnums.PolicyCategory;
import com.nextrisk.policy.dto.PolicyDtos.AiGapCheckResponse;
import com.nextrisk.policy.dto.PolicyDtos.CampaignCreateRequest;
import com.nextrisk.policy.dto.PolicyDtos.CampaignResponse;
import com.nextrisk.policy.dto.PolicyDtos.DraftRevisionResultResponse;
import com.nextrisk.policy.dto.PolicyDtos.PolicyCreateRequest;
import com.nextrisk.policy.dto.PolicyDtos.PolicyDetailResponse;
import com.nextrisk.policy.dto.PolicyDtos.PolicyOverviewResponse;
import com.nextrisk.policy.dto.PolicyDtos.PolicyPageResponse;
import com.nextrisk.policy.dto.PolicyDtos.PolicyUpdateRequest;
import com.nextrisk.policy.dto.PolicyDtos.PublishVersionRequest;
import com.nextrisk.policy.dto.PolicyDtos.ReminderResponse;
import com.nextrisk.policy.dto.PolicyDtos.StageUpdateRequest;
import com.nextrisk.policy.dto.PolicyDtos.TraceabilityRowResponse;
import com.nextrisk.policy.dto.PolicyDtos.WorkflowActionRequest;
import com.nextrisk.policy.dto.PolicyDtos.WorkflowCardResponse;
import com.nextrisk.policy.service.PolicyLifecycleService;
import io.swagger.v3.oas.annotations.Operation;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Policy Lifecycle & Governance.
 * Read: Admin, CISO, GRC Analyst, SOC Analyst, IT Manager, Exec Mgmt.
 * Write: Admin, CISO, GRC Analyst.
 */
@RestController
@RequestMapping("/api/policies")
@Tag(name = "Policy Lifecycle & Governance")
@SecurityRequirement(name = "bearerAuth")
public class PolicyLifecycleController {

    static final String READ = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST', 'SOC_ANALYST', 'IT_MANAGER', 'EXEC_MGMT')";
    static final String WRITE = "hasAnyRole('ADMIN', 'CISO', 'GRC_ANALYST')";

    private final PolicyLifecycleService service;

    public PolicyLifecycleController(PolicyLifecycleService service) {
        this.service = service;
    }

    @GetMapping("/overview")
    @PreAuthorize(READ)
    @Operation(summary = "Top 6 KPIs, Policy Lifecycle Pipeline, Department Attestation, and Governance Action Queue")
    public PolicyOverviewResponse overview() {
        return service.overview();
    }

    @GetMapping
    @PreAuthorize(READ)
    @Operation(summary = "Tab 1: Policy Master Register with search, category, framework, stage filters, and pagination")
    public PolicyPageResponse listPolicies(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) PolicyCategory category,
            @RequestParam(required = false) String framework,
            @RequestParam(required = false) LifecycleStage stage,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.listPolicies(search, category, framework, stage, page, size);
    }

    @GetMapping("/{id}")
    @PreAuthorize(READ)
    @Operation(summary = "Modal: Policy Details — metadata, 5-step stage bar, key clauses, linked GRC entities, and version history")
    public PolicyDetailResponse getPolicy(@PathVariable Long id) {
        return service.getPolicy(id);
    }

    @PostMapping
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal: Draft New Enterprise Policy (creates v1.0 Draft policy)")
    public ResponseEntity<PolicyDetailResponse> createPolicy(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody PolicyCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.createPolicy(AuthService.userIdFrom(jwt.getSubject()), request));
    }

    @PutMapping("/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Update an existing enterprise policy")
    public PolicyDetailResponse updatePolicy(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody PolicyUpdateRequest request) {
        return service.updatePolicy(AuthService.userIdFrom(jwt.getSubject()), id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Delete an enterprise policy")
    public ResponseEntity<Void> deletePolicy(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        service.deletePolicy(AuthService.userIdFrom(jwt.getSubject()), id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/stage")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal: Interactive 5-step lifecycle stage update (click step to update)")
    public PolicyDetailResponse updateStage(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody StageUpdateRequest request) {
        return service.updateStage(AuthService.userIdFrom(jwt.getSubject()), id, request);
    }

    @PostMapping("/{id}/versions")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal: Publish a new Minor (+0.1) or Major (+1.0) policy version with changelog note")
    public ResponseEntity<PolicyDetailResponse> publishVersion(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody PublishVersionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.publishVersion(AuthService.userIdFrom(jwt.getSubject()), id, request));
    }

    @PostMapping("/{id}/approve-publish")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal footer: Approve & publish policy immediately")
    public PolicyDetailResponse approveAndPublish(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        return service.approveAndPublish(AuthService.userIdFrom(jwt.getSubject()), id);
    }

    @GetMapping(value = "/{id}/brief", produces = "text/markdown")
    @PreAuthorize(READ)
    @Operation(summary = "Modal footer: Download policy brief (.md)")
    public ResponseEntity<byte[]> downloadBrief(@PathVariable Long id) {
        PolicyDetailResponse detail = service.getPolicy(id);
        byte[] body = service.generatePolicyBriefMarkdown(id).getBytes(StandardCharsets.UTF_8);
        String filename = detail.policyCode().toLowerCase() + "-brief-" + detail.version() + ".md";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(new MediaType("text", "markdown", StandardCharsets.UTF_8))
                .body(body);
    }

    @PostMapping("/{id}/remind")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal footer: Trigger attestation reminder for a policy")
    public ReminderResponse triggerPolicyReminder(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        return service.triggerPolicyAttestationReminder(AuthService.userIdFrom(jwt.getSubject()), id);
    }

    @GetMapping("/workflows")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 2: Active Approval & Review Workflows with 4-stage stepper")
    public List<WorkflowCardResponse> listWorkflows() {
        return service.listWorkflows();
    }

    @PostMapping("/{id}/workflow/advance")
    @PreAuthorize(WRITE)
    @Operation(summary = "Tab 2: Approve & Advance policy to next workflow stage")
    public WorkflowCardResponse advanceWorkflow(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @RequestBody(required = false) WorkflowActionRequest request) {
        return service.advanceWorkflow(AuthService.userIdFrom(jwt.getSubject()), id, request);
    }

    @PostMapping("/{id}/workflow/request-revisions")
    @PreAuthorize(WRITE)
    @Operation(summary = "Tab 2: Request Revisions and return policy to Author / Draft")
    public WorkflowCardResponse requestRevisions(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @RequestBody(required = false) WorkflowActionRequest request) {
        return service.requestRevisions(AuthService.userIdFrom(jwt.getSubject()), id, request);
    }

    @GetMapping("/campaigns")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 3: Employee Attestation Campaigns")
    public List<CampaignResponse> listCampaigns() {
        return service.listCampaigns();
    }

    @PostMapping("/campaigns")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal: Launch Employee Attestation Campaign")
    public ResponseEntity<CampaignResponse> createCampaign(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CampaignCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.createCampaign(AuthService.userIdFrom(jwt.getSubject()), request));
    }

    @PostMapping("/campaigns/{id}/remind")
    @PreAuthorize(WRITE)
    @Operation(summary = "Tab 3: Send Reminder to pending employees for a campaign")
    public ReminderResponse sendCampaignReminder(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        return service.sendCampaignReminder(AuthService.userIdFrom(jwt.getSubject()), id);
    }

    @GetMapping("/traceability")
    @PreAuthorize(READ)
    @Operation(summary = "Tab 4: Version History & Cross-Framework Mapping traceability table")
    public List<TraceabilityRowResponse> listTraceability() {
        return service.listTraceability();
    }

    @GetMapping("/ai-gap-check")
    @PreAuthorize(READ)
    @Operation(summary = "Modal: AI Policy Gap Check (ISO 27001:2022 & PCI-DSS v4.0)")
    public AiGapCheckResponse aiGapCheck() {
        return service.aiGapCheck();
    }

    @PostMapping("/ai-gap-check/{gapId}/draft-revision")
    @PreAuthorize(WRITE)
    @Operation(summary = "Modal: Create Draft Revision from an AI Policy Alignment Gap")
    public DraftRevisionResultResponse createDraftRevisionFromGap(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long gapId) {
        return service.createDraftRevisionFromGap(AuthService.userIdFrom(jwt.getSubject()), gapId);
    }

    @GetMapping(value = "/export", produces = "text/csv")
    @PreAuthorize(READ)
    @Operation(summary = "Header: Export Policy Register (CSV)")
    public ResponseEntity<byte[]> exportCsv() {
        byte[] body = ("\uFEFF" + service.exportCsv()).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"truvia-policy-register-" + LocalDate.now(ZoneOffset.UTC) + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }
}
