package com.nextrisk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nextrisk.auth.entity.Role;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class RiskExceptionIntegrationTest extends AbstractIntegrationTest {

    private String loginAs(String email, String role) throws Exception {
        createUser(email, role);
        return accessToken(login(email, PASSWORD, false));
    }

    @Test
    void overviewRegisterApprovalQueueMatrixAndTraceabilityMatchDesign() throws Exception {
        String token = loginAs("grc.exc@truvia.io", Role.GRC_ANALYST);

        mvc.perform(get("/api/risk-exceptions/overview").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeExceptions").value(4))
                .andExpect(jsonPath("$.expiringSoon").value(2))
                .andExpect(jsonPath("$.pendingApproval").value(2))
                .andExpect(jsonPath("$.highCriticalExposure").value(4))
                .andExpect(jsonPath("$.compensatingControlsVerifiedPct").value(83))
                .andExpect(jsonPath("$.escalatedToCapOrOverdue").value(5))
                .andExpect(jsonPath("$.criticalCount").value(2))
                .andExpect(jsonPath("$.highCount").value(5))
                .andExpect(jsonPath("$.mediumCount").value(3))
                .andExpect(jsonPath("$.lowCount").value(2))
                .andExpect(jsonPath("$.lifecyclePipeline", hasSize(6)))
                .andExpect(jsonPath("$.frameworkBreakdown", hasSize(4)))
                .andExpect(jsonPath("$.expiryWatchlist", hasSize(3)));

        mvc.perform(get("/api/risk-exceptions")
                        .param("framework", "PCI_DSS_V4")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[0].exceptionCode").value("EXC-002"));

        mvc.perform(get("/api/risk-exceptions/approval-queue").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)));

        mvc.perform(get("/api/risk-exceptions/compensating-controls").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(6)));

        mvc.perform(get("/api/risk-exceptions/traceability").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matrix", hasSize(12)));
    }

    @Test
    void fullWaiverCrudLifecycleRenewCapCompensatingAiCheckAndRbacFlow() throws Exception {
        String token = loginAs("ciso.exc@truvia.io", Role.CISO);

        Map<String, Object> createBody = Map.ofEntries(
                Map.entry("title", "Temporary SSH Key Rotation Deferral on Legacy Billing Host"),
                Map.entry("framework", "ISO_27001"),
                Map.entry("linkedControlOrPolicy", "ISO-A.8.8 / POL-004"),
                Map.entry("affectedAsset", "AST-001 API-Payment-Srv"),
                Map.entry("linkedRiskId", "RSK-004"),
                Map.entry("severity", "HIGH"),
                Map.entry("requestedDurationDays", 60),
                Map.entry("owner", "DevOps Lead"),
                Map.entry("businessJustification", "Legacy billing host scheduled for Q1 replacement."),
                Map.entry("technicalRootCause", "SSH daemon lacks automated vault rotation agent."),
                Map.entry("compensatingControl", "Bastion-only IP allowlist + SIEM SSH session recording"));

        MvcResult created = mvc.perform(post("/api/risk-exceptions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(createBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.exceptionCode").value("EXC-013"))
                .andExpect(jsonPath("$.linkedControl").value("ISO-A.8.8"))
                .andExpect(jsonPath("$.linkedPolicy").value("POL-004"))
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"))
                .andReturn();

        long excId = json.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        // Update & interactive stage update
        mvc.perform(put("/api/risk-exceptions/" + excId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("owner", "Platform Security", "severity", "CRITICAL"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.owner").value("Platform Security"))
                .andExpect(jsonPath("$.severity").value("CRITICAL"));

        mvc.perform(patch("/api/risk-exceptions/" + excId + "/stage")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("status", "GRC_REVIEW"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lifecycleStep").value(2));

        // Approve waiver & verify compensating control
        mvc.perform(post("/api/risk-exceptions/" + excId + "/approve").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.lifecycleStep").value(4));

        mvc.perform(patch("/api/risk-exceptions/" + excId + "/compensating-control")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("status", "VERIFIED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.compensatingStatus").value("VERIFIED"));

        // Renew twice (1/2, 2/2) then 3rd renewal hits 409 Conflict!
        mvc.perform(post("/api/risk-exceptions/" + excId + "/renew").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.renewalsUsed").value(1));

        mvc.perform(post("/api/risk-exceptions/" + excId + "/renew").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.renewalsUsed").value(2));

        mvc.perform(post("/api/risk-exceptions/" + excId + "/renew").header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict());

        // Escalate to CAP, download markdown brief, revoke & close, export CSV
        mvc.perform(post("/api/risk-exceptions/" + excId + "/escalate-cap").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fallbackCapCode").value("CAP-050"));

        mvc.perform(get("/api/risk-exceptions/" + excId + "/brief").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("exc-013-waiver-brief.md")))
                .andExpect(content().string(containsString("# EXC-013")));

        mvc.perform(post("/api/risk-exceptions/" + excId + "/revoke").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVOKED_CLOSED"));

        mvc.perform(get("/api/risk-exceptions/export").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("EXC-013")));

        // AI Check + Send Reminders + Auto-Create CAP
        mvc.perform(get("/api/risk-exceptions/ai-check").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.findings", hasSize(3)));

        mvc.perform(post("/api/risk-exceptions/ai-check/send-reminders").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.affectedCount").value(4));

        mvc.perform(post("/api/risk-exceptions/ai-check/auto-create-cap").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.affectedCount").value(2));

        // Delete created exception
        mvc.perform(delete("/api/risk-exceptions/" + excId).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // RBAC check: SOC Analyst is read-only
        String socToken = loginAs("soc.exc@truvia.io", Role.SOC_ANALYST);
        mvc.perform(get("/api/risk-exceptions/overview").header("Authorization", "Bearer " + socToken))
                .andExpect(status().isOk());
        mvc.perform(post("/api/risk-exceptions/ai-check/send-reminders")
                        .header("Authorization", "Bearer " + socToken))
                .andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM risk_exceptions", Integer.class)).isEqualTo(12);
    }
}
