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

class CrossFrameworkIntegrationTest extends AbstractIntegrationTest {

    @Test
    void fullUcmCrossWalkSharedEvidenceCascadeAiHarmonizerAndCsvFlow() throws Exception {
        createUser("grc@truvia.com", Role.GRC_ANALYST);
        String token = accessToken(login("grc@truvia.com", PASSWORD, false));

        // 1. Map Unified Control (UCM)
        Map<String, Object> ucm = new LinkedHashMap<>();
        ucm.put("title", "Encryption at Rest (AES-256) & Cryptographic Key Lifecycle");
        ucm.put("domain", "Cryptography");
        ucm.put("iso27001Clause", "ISO-A.8.24");
        ucm.put("pciDssReq", "PCI-Req-3.4 & 3.5");
        ucm.put("nistCsfSubcat", "NIST-PR.DS-01");
        ucm.put("soc2Criteria", "SOC2-CC6.1");
        ucm.put("cisV8Control", "CIS-3.11");
        ucm.put("equivalenceType", "SUPERSET");
        ucm.put("harmonizationStatus", "CASCADING_FAIL");
        ucm.put("deltaGapNote", "EVD-014 DB-CardVault Backup Log failed AES-256 verification.");
        ucm.put("primaryEvidenceCode", "EVD-014");

        MvcResult ucmRes = mvc.perform(post("/api/cross-framework/ucms")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(ucm)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ucmCode").value(org.hamcrest.Matchers.startsWith("UCM-")))
                .andExpect(jsonPath("$.mappedFrameworksCount").value(5))
                .andReturn();
        long ucmId = json.readTree(ucmRes.getResponse().getContentAsString()).get("id").asLong();
        String ucmCode = json.readTree(ucmRes.getResponse().getContentAsString()).get("ucmCode").asText();

        // 2. Framework-to-Framework Cross-Walk Comparator
        mvc.perform(get("/api/cross-framework/cross-walk")
                        .param("source", "ISO_27001")
                        .param("target", "PCI_DSS")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.directOverlapPct").value(100))
                .andExpect(jsonPath("$.mappedPairsCount").value(1))
                .andExpect(jsonPath("$.deltaGapsCount").value(1));

        // 3. Shared Evidence & Verify
        MvcResult evRes = mvc.perform(post("/api/cross-framework/evidence")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "evidenceCode", "EVD-014",
                                "artifactTitle", "DB-CardVault AES-256 Backup Verification Log",
                                "linkedUcms", ucmCode,
                                "frameworksSatisfied", "ISO 27001, PCI-DSS v4.0, NIST CSF 2.0, SOC 2, CIS v8",
                                "reuseMultiplier", 5.0,
                                "owner", "Cloud Sec Lead"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationStatus").value("PENDING_VERIFICATION"))
                .andReturn();
        long evId = json.readTree(evRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/cross-framework/evidence/" + evId + "/verify")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.verifiedBy").value("Test User"));

        // 4. Cascade Correlation + Audit Log
        MvcResult casRes = mvc.perform(post("/api/cross-framework/cascades")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "findingCode", "PT-2026-07",
                                "sourceType", "OFFENSIVE_PENTEST",
                                "sourceTelemetry", "Offensive PenTest (DB-CardVault Backup)",
                                "ucmCode", ucmCode,
                                "cascadedViolations", "ISO A.8.24, PCI-Req-3.4 & 3.5, NIST PR.DS-01",
                                "riskCode", "RSK-005",
                                "capCode", "CAP-009"))))
                .andExpect(status().isCreated())
                .andReturn();
        long casId = json.readTree(casRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(get("/api/cross-framework/cascades").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correlations.length()").value(1))
                .andExpect(jsonPath("$.auditLog").isNotEmpty());

        // 5. AI Control Harmonizer
        mvc.perform(post("/api/cross-framework/ai-harmonizer/analyze")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "knownGap", "PCI-DSS v4.0 Req 3.5.1 — Cryptographic key rotation & AES-256 on DB-CardVault",
                                "clauseText", "Encrypt stored cardholder data using AES-256"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matchedUcmCode").value(ucmCode))
                .andExpect(jsonPath("$.mappedClauses.length()").value(5));

        // 6. Overview & CSV Export
        mvc.perform(get("/api/cross-framework/overview").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ucmCount").value(1))
                .andExpect(jsonPath("$.totalClausesCovered").value(5))
                .andExpect(jsonPath("$.frameworkCoverage.length()").value(5));

        MvcResult csv = mvc.perform(get("/api/cross-framework/export").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andReturn();
        assertThat(csv.getResponse().getContentAsString()).contains(ucmCode).contains("ISO-A.8.24");

        // Cleanup
        mvc.perform(delete("/api/cross-framework/cascades/" + casId).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/cross-framework/evidence/" + evId).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/cross-framework/ucms/" + ucmId).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
    }
}
