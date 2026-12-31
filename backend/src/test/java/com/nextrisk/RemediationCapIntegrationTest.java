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

import com.fasterxml.jackson.databind.JsonNode;
import com.nextrisk.auth.entity.Role;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class RemediationCapIntegrationTest extends AbstractIntegrationTest {

    private String loginAs(String email, String role) throws Exception {
        createUser(email, role);
        return accessToken(login(email, PASSWORD, false));
    }

    @Test
    void overviewRegisterKanbanVerificationAndTraceabilityMatchDesign() throws Exception {
        String token = loginAs("grc.cap@truvia.io", Role.GRC_ANALYST);

        mvc.perform(get("/api/remediation-caps/overview").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeCapTasks").value(11))
                .andExpect(jsonPath("$.overdueSlaBreached").value(3))
                .andExpect(jsonPath("$.criticalAndHighOpen").value(9))
                .andExpect(jsonPath("$.criticalOpen").value(4))
                .andExpect(jsonPath("$.highOpen").value(5))
                .andExpect(jsonPath("$.mediumOpen").value(2))
                .andExpect(jsonPath("$.lowOpen").value(0))
                .andExpect(jsonPath("$.pendingVerification").value(3))
                .andExpect(jsonPath("$.verifiedAndClosed").value(3))
                .andExpect(jsonPath("$.closureRatePct").value(21))
                .andExpect(jsonPath("$.lifecyclePipeline", hasSize(5)))
                .andExpect(jsonPath("$.sourceMix", hasSize(5)))
                .andExpect(jsonPath("$.escalationWatchlist", hasSize(3)));

        mvc.perform(get("/api/remediation-caps")
                        .param("priority", "CRITICAL")
                        .param("framework", "PCI-DSS")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.content[0].capCode").value("CAP-014"));

        mvc.perform(get("/api/remediation-caps/kanban").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].stage").value("ASSIGNED_PLANNED"))
                .andExpect(jsonPath("$[0].count").value(4))
                .andExpect(jsonPath("$[3].stage").value("VERIFIED_CLOSED"))
                .andExpect(jsonPath("$[3].count").value(3));

        mvc.perform(get("/api/remediation-caps/verification-queue").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(6)));

        mvc.perform(get("/api/remediation-caps/traceability").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matrix", hasSize(14)));
    }

    @Test
    void fullCapCrudMilestonesEvidenceVerifyRejectEscalateAndAiPrioritizerFlow() throws Exception {
        String token = loginAs("ciso.cap@truvia.io", Role.CISO);

        Map<String, Object> createBody = Map.ofEntries(
                Map.entry("title", "Deploy WAF Rate Limiting on Auth API"),
                Map.entry("triggerSource", "VULNERABILITY_CVE"),
                Map.entry("linkedTriggerId", "CVE-2025-1102"),
                Map.entry("linkedRiskCode", "RSK-015"),
                Map.entry("affectedAsset", "API-Auth-Srv"),
                Map.entry("businessService", "Identity & IAM"),
                Map.entry("owner", "DevOps Lead"),
                Map.entry("priority", "HIGH"),
                Map.entry("dueDate", "2026-12-22"),
                Map.entry("mappedControls", "ISO-A.8.8, PCI-6.3.3"),
                Map.entry("rootCauseNotes", "Missing per-IP rate limiting on /api/auth/login."),
                Map.entry("milestones", List.of("Configure WAF rate limit rule", "Verify 429 load test")));

        MvcResult created = mvc.perform(post("/api/remediation-caps")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(createBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.capCode").value("CAP-015"))
                .andExpect(jsonPath("$.stage").value("ASSIGNED_PLANNED"))
                .andExpect(jsonPath("$.milestones", hasSize(2)))
                .andExpect(jsonPath("$.progressPct").value(0))
                .andReturn();

        JsonNode createdNode = json.readTree(created.getResponse().getContentAsString());
        long capId = createdNode.get("id").asLong();
        long ms1Id = createdNode.get("milestones").get(0).get("id").asLong();

        // Toggle milestone 1 -> 50% progress
        mvc.perform(patch("/api/remediation-caps/" + capId + "/milestones/" + ms1Id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("completed", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.progressPct").value(50));

        // Add 3rd milestone -> 33% progress
        mvc.perform(post("/api/remediation-caps/" + capId + "/milestones")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("title", "Upload WAF export to Evidence Repo"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.milestones", hasSize(3)))
                .andExpect(jsonPath("$.progressPct").value(33));

        // Attach evidence
        mvc.perform(post("/api/remediation-caps/" + capId + "/evidence")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("artifactName", "WAF_RateLimit_Proof.pdf", "fileType", "PDF"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.evidence", hasSize(1)));

        // Save governance details
        mvc.perform(put("/api/remediation-caps/" + capId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "owner", "Platform Security",
                                "priority", "CRITICAL",
                                "dueDate", "2026-12-20",
                                "rootCauseNotes", "Updated rate limit threshold to 60 req/min"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.owner").value("Platform Security"))
                .andExpect(jsonPath("$.priority").value("CRITICAL"));

        // Advance stage & reject & verify-close
        mvc.perform(post("/api/remediation-caps/" + capId + "/advance-stage")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stage").value("IN_REMEDIATION"));

        mvc.perform(patch("/api/remediation-caps/" + capId + "/stage")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("stage", "PENDING_VERIFICATION"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stage").value("PENDING_VERIFICATION"));

        mvc.perform(post("/api/remediation-caps/" + capId + "/reject")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("reason", "Need production WAF logs"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stage").value("IN_REMEDIATION"));

        mvc.perform(post("/api/remediation-caps/" + capId + "/escalate")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.escalated").value(true));

        mvc.perform(post("/api/remediation-caps/" + capId + "/verify-close")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stage").value("VERIFIED_CLOSED"))
                .andExpect(jsonPath("$.progressPct").value(100));

        // Brief (.md) & CSV export
        mvc.perform(get("/api/remediation-caps/" + capId + "/brief").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("cap-015-brief.md")))
                .andExpect(content().string(containsString("# CAP-015")));

        mvc.perform(get("/api/remediation-caps/export").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("CAP-015")));

        // AI Prioritizer & Auto-Escalate
        mvc.perform(get("/api/remediation-caps/ai-prioritizer").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topPrioritized", hasSize(5)))
                .andExpect(jsonPath("$.topPrioritized[0].aiScore").value(97));

        mvc.perform(post("/api/remediation-caps/ai-prioritizer/auto-escalate").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.escalatedCount").value(3));

        // Delete created CAP
        mvc.perform(delete("/api/remediation-caps/" + capId).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // RBAC check: SOC Analyst is read-only
        String socToken = loginAs("soc.cap@truvia.io", Role.SOC_ANALYST);
        mvc.perform(get("/api/remediation-caps/overview").header("Authorization", "Bearer " + socToken))
                .andExpect(status().isOk());
        mvc.perform(post("/api/remediation-caps/ai-prioritizer/auto-escalate")
                        .header("Authorization", "Bearer " + socToken))
                .andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM remediation_caps", Integer.class)).isEqualTo(14);
    }
}
