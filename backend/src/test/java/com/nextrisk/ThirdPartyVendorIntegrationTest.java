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

class ThirdPartyVendorIntegrationTest extends AbstractIntegrationTest {

    private String loginAs(String email, String role) throws Exception {
        createUser(email, role);
        return accessToken(login(email, PASSWORD, false));
    }

    @Test
    void overviewRegisterAssessmentsContractsAndTraceabilityMatchDesign() throws Exception {
        String token = loginAs("grc.vendor@truvia.io", Role.GRC_ANALYST);

        mvc.perform(get("/api/vendors/overview").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalActiveVendors").value(12))
                .andExpect(jsonPath("$.criticalAndHighTier").value(9))
                .andExpect(jsonPath("$.assessmentsDueOrOverdue").value(6))
                .andExpect(jsonPath("$.avgSecurityPostureScore").value(81))
                .andExpect(jsonPath("$.tier1Count").value(4))
                .andExpect(jsonPath("$.tier2Count").value(5))
                .andExpect(jsonPath("$.tier3Count").value(2))
                .andExpect(jsonPath("$.tier4Count").value(1))
                .andExpect(jsonPath("$.dueDiligenceCount").value(1))
                .andExpect(jsonPath("$.activeMonitoringCount").value(8))
                .andExpect(jsonPath("$.annualReviewCount").value(2))
                .andExpect(jsonPath("$.offboardingCount").value(1))
                .andExpect(jsonPath("$.compliancePosture", hasSize(4)))
                .andExpect(jsonPath("$.watchlistAlerts", hasSize(3)));

        mvc.perform(get("/api/vendors")
                        .param("tier", "TIER_1_CRITICAL")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[0].vendorCode").value("VND-001"));

        mvc.perform(get("/api/vendors/assessments").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(12)));

        mvc.perform(get("/api/vendors/contracts").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(12)));

        mvc.perform(get("/api/vendors/traceability").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fourthPartyConcentration[0].subProcessor").value("AWS eu-central-1"))
                .andExpect(jsonPath("$.fourthPartyConcentration[0].vendorCount").value(6))
                .andExpect(jsonPath("$.matrix", hasSize(12)));
    }

    @Test
    void fullVendorOnboardingLifecycleArtifactsAssessmentsContractsAiScanAndRbac() throws Exception {
        String token = loginAs("ciso.vendor@truvia.io", Role.CISO);

        Map<String, Object> onboardBody = Map.ofEntries(
                Map.entry("legalName", "FinShield Fraud Analytics Inc."),
                Map.entry("category", "PAYMENT_FINTECH"),
                Map.entry("riskTier", "TIER_2_HIGH"),
                Map.entry("businessService", "Online Checkout & Payment"),
                Map.entry("owner", "GRC Manager"),
                Map.entry("applicableFramework", "BOTH"),
                Map.entry("breachSlaHours", 48),
                Map.entry("subProcessors", "AWS eu-central-1, Cloudflare"),
                Map.entry("iso27001Valid", true),
                Map.entry("soc2Valid", true),
                Map.entry("pciAocValid", false),
                Map.entry("dpaSigned", true));

        MvcResult created = mvc.perform(post("/api/vendors")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(onboardBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.vendorCode").value("VND-013"))
                .andExpect(jsonPath("$.lifecycleStage").value("DUE_DILIGENCE"))
                .andExpect(jsonPath("$.securityScore").value(90))
                .andReturn();

        long vendorId = json.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        // Update live risk tier, status & posture score
        mvc.perform(put("/api/vendors/" + vendorId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "riskTier", "TIER_1_CRITICAL",
                                "vendorStatus", "AT_RISK",
                                "securityScore", 74))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.riskTier").value("TIER_1_CRITICAL"))
                .andExpect(jsonPath("$.securityScore").value(74));

        // Update TPRM lifecycle stage & verify PCI AoC artifact
        mvc.perform(patch("/api/vendors/" + vendorId + "/stage")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("stage", "ACTIVE_MONITORING"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lifecycleStage").value("ACTIVE_MONITORING"));

        mvc.perform(patch("/api/vendors/" + vendorId + "/artifacts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("pciAocValid", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pciAocValid").value(true));

        // Assessments reminder + approve, contract renewal flag, escalate risk, open CAP
        mvc.perform(post("/api/vendors/" + vendorId + "/assessments/remind").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.action").value("SEND_REMINDER"));

        mvc.perform(post("/api/vendors/" + vendorId + "/assessments/approve").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.completionPct").value(100));

        mvc.perform(post("/api/vendors/" + vendorId + "/contracts/flag-renewal").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.action").value("FLAG_RENEWAL"));

        mvc.perform(post("/api/vendors/" + vendorId + "/escalate-risk").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linkedRiskCode").value("RSK-021"));

        mvc.perform(post("/api/vendors/" + vendorId + "/open-cap").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linkedCapCode").value("CAP-016"));

        // Download markdown brief, AI scan, CSV export
        mvc.perform(get("/api/vendors/" + vendorId + "/brief").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("vnd-013-risk-brief.md")))
                .andExpect(content().string(containsString("# VND-013")));

        mvc.perform(get("/api/vendors/ai-scan").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.findings", hasSize(4)));

        mvc.perform(get("/api/vendors/export").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("VND-013")));

        // Delete onboarded vendor
        mvc.perform(delete("/api/vendors/" + vendorId).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // RBAC check: SOC Analyst is read-only
        String socToken = loginAs("soc.vendor@truvia.io", Role.SOC_ANALYST);
        mvc.perform(get("/api/vendors/overview").header("Authorization", "Bearer " + socToken))
                .andExpect(status().isOk());
        mvc.perform(post("/api/vendors")
                        .header("Authorization", "Bearer " + socToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(onboardBody)))
                .andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM third_party_vendors", Integer.class)).isEqualTo(12);
    }
}
