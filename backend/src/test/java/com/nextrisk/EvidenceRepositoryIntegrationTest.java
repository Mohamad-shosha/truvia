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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EvidenceRepositoryIntegrationTest extends AbstractIntegrationTest {

    @Test
    void fullEvidenceRepositoryAiQueueSchedulesPackagesAndCsvFlow() throws Exception {
        createUser("grc@truvia.com", Role.GRC_ANALYST);
        String token = accessToken(login("grc@truvia.com", PASSWORD, false));

        // 1. Upload New Audit Evidence (+ Run AI Check)
        Map<String, Object> ev = new LinkedHashMap<>();
        ev.put("title", "DB-CardVault Backup Log");
        ev.put("fileName", "DB-CardVault_Backup_Nov2026.log");
        ev.put("fileType", "LOG_FILE");
        ev.put("fileSizeLabel", "4.2 MB");
        ev.put("frameworkScope", "BOTH_ISO_PCI");
        ev.put("collectionMethod", "AUTOMATED");
        ev.put("linkedControls", "PCI-Req-3.4, ISO-A.8.24");
        ev.put("linkedAsset", "DB-CardVault");
        ev.put("linkedService", "Core Banking API");
        ev.put("linkedRisks", "RSK-005");
        ev.put("owner", "DBA / Cloud Sec");
        ev.put("validUntil", "2027-06-30");

        MvcResult created = mvc.perform(post("/api/evidence-repository/artifacts")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(ev)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.artifact.evidenceCode").value(org.hamcrest.Matchers.startsWith("EVD-")))
                .andExpect(jsonPath("$.artifact.sha256Hash").isNotEmpty())
                .andExpect(jsonPath("$.aiChecks.length()").value(4))
                .andExpect(jsonPath("$.auditTrail.length()").value(2))
                .andReturn();
        long artId = json.readTree(created.getResponse().getContentAsString()).get("artifact").get("id").asLong();

        // 2. Verify With AI, Link CAP, Save Notes, Approve Override
        mvc.perform(post("/api/evidence-repository/artifacts/" + artId + "/verify-ai")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.artifact.aiCheckStatus").value("VERIFIED"));

        mvc.perform(post("/api/evidence-repository/artifacts/" + artId + "/cap")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linkedCapCode").value(org.hamcrest.Matchers.startsWith("CAP-")));

        mvc.perform(put("/api/evidence-repository/artifacts/" + artId)
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("reviewerNotes", "Verified by QSA lead"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewerNotes").value("Verified by QSA lead"));

        mvc.perform(get("/api/evidence-repository/ai-queue").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mvc.perform(post("/api/evidence-repository/artifacts/" + artId + "/approve")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("APPROVED"));

        mvc.perform(post("/api/evidence-repository/ai-verifier/run").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scannedArtifacts").value(1));

        // 3. Collection Schedule & Trigger Collection
        MvcResult schRes = mvc.perform(post("/api/evidence-repository/schedules")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "artifactTitle", "AWS IAM MFA Enforcement Export",
                                "linkedEvidenceCode", "EVD-008",
                                "cadence", "QUARTERLY",
                                "controlsCovered", "ISO-A.8.5, PCI-Req-8.4",
                                "collectionSource", "Automated API (AWS Config)",
                                "nextDueDate", "2027-01-15"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.scheduleCode").value(org.hamcrest.Matchers.startsWith("SCH-")))
                .andReturn();
        long schId = json.readTree(schRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/evidence-repository/schedules/" + schId + "/trigger")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastCollectedAt").isNotEmpty());

        // 4. Overview, Packages & CSV Export
        mvc.perform(get("/api/evidence-repository/overview").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalArtifacts").value(1))
                .andExpect(jsonPath("$.approvedVerifiedPct").value(100));

        mvc.perform(get("/api/evidence-repository/packages").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bundles.length()").value(3))
                .andExpect(jsonPath("$.crossMappings.length()").value(1));

        MvcResult csv = mvc.perform(get("/api/evidence-repository/export")
                        .param("bundle", "ISO")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andReturn();
        assertThat(csv.getResponse().getContentAsString()).contains("DB-CardVault Backup Log");

        // Cleanup
        mvc.perform(delete("/api/evidence-repository/schedules/" + schId).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/evidence-repository/artifacts/" + artId).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
    }
}
