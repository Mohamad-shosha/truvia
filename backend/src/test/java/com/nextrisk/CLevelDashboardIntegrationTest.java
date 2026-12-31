package com.nextrisk;

import com.nextrisk.auth.entity.Role;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CLevelDashboardIntegrationTest extends AbstractIntegrationTest {

    @Test
    void fullCLevelDashboardServicesQuadrantBriefRegulatoryConvergenceApprovalsAndExportFlow() throws Exception {
        createUser("ciso@truvia.com", Role.CISO);
        String token = accessToken(login("ciso@truvia.com", PASSWORD, false));

        // 1. Create two business service FAIR/ALE exposures
        Map<String, Object> srv1 = new LinkedHashMap<>();
        srv1.put("serviceCode", "SRV-01");
        srv1.put("serviceName", "Online Checkout & Payment");
        srv1.put("businessUnit", "Digital Payments");
        srv1.put("executiveOwner", "VP Digital Payments");
        srv1.put("criticalityTier", "TIER_0_MISSION_CRITICAL");
        srv1.put("inherentLikelihood", 4);
        srv1.put("inherentImpact", 5);
        srv1.put("residualLikelihood", 3);
        srv1.put("residualImpact", 4);
        srv1.put("inherentAleUsd", 1450000);
        srv1.put("residualAleUsd", 480000);
        srv1.put("appetiteLimitUsd", 250000);
        srv1.put("pentestSignal", "PT-2026-09 (Auth Bypass / SQLi)");
        srv1.put("socSignal", "SOC-8841 (Anomalous Token Replay)");
        srv1.put("mappedControls", "PCI-Req-6.2, ISO-A.8.28, PCI-Req-12.8");
        srv1.put("linkedCapCode", "CAP-014");
        srv1.put("executiveAssessment", "High-velocity checkout API exposed to active exploitation attempts.");

        MvcResult s1Res = mvc.perform(post("/api/c-level/services")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(srv1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.serviceCode").value("SRV-01"))
                .andExpect(jsonPath("$.appetiteStatus").value("EXCEEDS_APPETITE"))
                .andExpect(jsonPath("$.controlRiskReductionPct").value(67))
                .andExpect(jsonPath("$.mappedControls.length()").value(3))
                .andReturn();
        long srv1Id = json.readTree(s1Res.getResponse().getContentAsString()).get("id").asLong();

        Map<String, Object> srv2 = new LinkedHashMap<>();
        srv2.put("serviceCode", "SRV-05");
        srv2.put("serviceName", "Partner Settlement API");
        srv2.put("businessUnit", "Open Banking");
        srv2.put("executiveOwner", "Head of Open Banking");
        srv2.put("criticalityTier", "TIER_1_HIGH");
        srv2.put("inherentLikelihood", 3);
        srv2.put("inherentImpact", 3);
        srv2.put("residualLikelihood", 2);
        srv2.put("residualImpact", 3);
        srv2.put("inherentAleUsd", 310000);
        srv2.put("residualAleUsd", 75000);
        srv2.put("appetiteLimitUsd", 250000);
        srv2.put("executiveAssessment", "Mutual TLS 1.3 keeps partner settlement well within risk appetite.");
        mvc.perform(post("/api/c-level/services")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(srv2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.appetiteStatus").value("WITHIN_APPETITE"));

        // Authorize mitigation & download Executive Brief (.md)
        mvc.perform(post("/api/c-level/services/" + srv1Id + "/authorize-mitigation")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mitigationAuthorized").value(true))
                .andExpect(jsonPath("$.authorizedBy").value("Test User"));

        MvcResult brief = mvc.perform(get("/api/c-level/services/" + srv1Id + "/brief")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/markdown"))
                .andReturn();
        assertThat(brief.getResponse().getContentAsString()).contains("Online Checkout & Payment").contains("CAP-014");

        // Heatmap quadrant drill-down (L2 x I3 Residual -> SRV-05)
        mvc.perform(get("/api/c-level/heatmap/quadrant")
                        .param("mode", "RESIDUAL")
                        .param("likelihood", "2")
                        .param("impact", "3")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1))
                .andExpect(jsonPath("$.services[0].serviceCode").value("SRV-05"));

        // 2. Regulatory Posture
        MvcResult regRes = mvc.perform(post("/api/c-level/regulatory-posture")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "frameworkName", "ISO/IEC 27001:2022 (ISMS)",
                                "currentReadinessPct", 82,
                                "boardTargetPct", 95,
                                "nextAuditWindow", "42 Days (Stage 2 Surveillance)",
                                "regulatoryExposure", "$420k Contractual Penalty",
                                "sharedControlsPct", 68))))
                .andExpect(status().isCreated())
                .andReturn();
        long regId = json.readTree(regRes.getResponse().getContentAsString()).get("id").asLong();

        // 3. Convergence Intelligence
        MvcResult convRes = mvc.perform(post("/api/c-level/convergence")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "pentestFinding", "PT-2026-09: Payment API Auth Bypass & SQLi",
                                "socTelemetry", "SOC-8841: Anomalous Token Replay (142 bursts)",
                                "cveExploitIntel", "CVE-2024-3888 (CVSS 9.8 · KEV)",
                                "businessRiskScore", 92,
                                "riskSeverity", "CRITICAL",
                                "mappedControls", "PCI-Req-6.2, ISO-A.8.28",
                                "remediationCap", "CAP-014 (In Verification)"))))
                .andExpect(status().isCreated())
                .andReturn();
        long convId = json.readTree(convRes.getResponse().getContentAsString()).get("id").asLong();

        // 4. Board Approvals Queue (Create -> Request Review -> Approve & Sign Off)
        MvcResult appRes = mvc.perform(post("/api/c-level/approvals")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "decisionCode", "CAP-014",
                                "title", "Approve $45k Emergency WAF & SQLi Hotfix",
                                "governanceType", "CAPITAL_REMEDIATION",
                                "financialImpact", "Reduces Checkout ALE by $620k",
                                "sponsor", "VP Digital Payments"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_SIGN_OFF"))
                .andReturn();
        long appId = json.readTree(appRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/c-level/approvals/" + appId + "/request-review")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("reviewNotes", "Confirm Q4 budget allocation"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVIEW_REQUESTED"));

        mvc.perform(post("/api/c-level/approvals/" + appId + "/approve")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.signedBy").value("Test User"))
                .andExpect(jsonPath("$.signedAt").isNotEmpty());

        // 5. C-Level Overview, AI Briefing & Board Pack CSV Export
        mvc.perform(get("/api/c-level/overview")
                        .param("period", "Q4_2026")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalServicesCount").value(2))
                .andExpect(jsonPath("$.servicesAboveAppetiteCount").value(1))
                .andExpect(jsonPath("$.unifiedComplianceReadinessPct").value(82))
                .andExpect(jsonPath("$.criticalPentestCount").value(1))
                .andExpect(jsonPath("$.activeKevsCount").value(1))
                .andExpect(jsonPath("$.inherentHeatmap.length()").value(25))
                .andExpect(jsonPath("$.residualHeatmap.length()").value(25))
                .andExpect(jsonPath("$.aiBoardAdvisor.length()").value(2));

        mvc.perform(post("/api/c-level/ai-briefing")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.executiveSummary").isNotEmpty());

        MvcResult csvRes = mvc.perform(get("/api/c-level/export")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andReturn();
        assertThat(csvRes.getResponse().getContentAsString()).contains("SRV-01").contains("Online Checkout & Payment");

        // Cleanup delete checks
        mvc.perform(delete("/api/c-level/approvals/" + appId).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/c-level/convergence/" + convId).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/c-level/regulatory-posture/" + regId).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/c-level/services/" + srv1Id).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
    }

    @Test
    void rbacAllowsGrcReadOnlyAndBlocksSoc() throws Exception {
        createUser("grc@truvia.com", Role.GRC_ANALYST);
        String grcToken = accessToken(login("grc@truvia.com", PASSWORD, false));
        mvc.perform(get("/api/c-level/overview").header("Authorization", bearer(grcToken)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/c-level/approvals")
                        .header("Authorization", bearer(grcToken))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "decisionCode", "EXC-999",
                                "title", "Blocked",
                                "governanceType", "RISK_APPETITE_WAIVER",
                                "financialImpact", "$10k",
                                "sponsor", "GRC"))))
                .andExpect(status().isForbidden());

        createUser("soc@truvia.com", Role.SOC_ANALYST);
        String socToken = accessToken(login("soc@truvia.com", PASSWORD, false));
        mvc.perform(get("/api/c-level/overview").header("Authorization", bearer(socToken)))
                .andExpect(status().isForbidden());
    }
}
