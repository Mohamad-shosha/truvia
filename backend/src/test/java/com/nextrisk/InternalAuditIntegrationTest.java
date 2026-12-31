package com.nextrisk;

import com.nextrisk.auth.entity.Role;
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

class InternalAuditIntegrationTest extends AbstractIntegrationTest {

    @Test
    void fullInternalAuditsFindingsWorkpaperAutoNcrBriefsAndCsvFlow() throws Exception {
        createUser("grc@truvia.com", Role.GRC_ANALYST);
        String token = accessToken(login("grc@truvia.com", PASSWORD, false));

        // 1. Schedule audit & advance stage
        MvcResult audRes = mvc.perform(post("/api/internal-audits/audits")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "title", "ISO/IEC 27001:2022 Annual ISMS Internal Audit",
                                "framework", "ISO_27001_2022",
                                "scope", "Full ISMS (Clauses 4-10 & Annex A.5-A.8)",
                                "leadAuditor", "Adham Shehata",
                                "stage", "PLANNED",
                                "targetDate", "2026-12-22"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.auditCode").value(org.hamcrest.Matchers.startsWith("AUD-2026-")))
                .andReturn();
        long auditId = json.readTree(audRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/internal-audits/audits/" + auditId + "/advance-stage")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stage").value("FIELDWORK"));

        // 2. Add workpaper & record FAIL -> automatically logs a Major NCR finding!
        MvcResult wpRes = mvc.perform(post("/api/internal-audits/workpapers")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "auditId", auditId,
                                "controlCode", "PCI-Req-3.4",
                                "controlTitle", "Protect Stored Account Data (AES-256)",
                                "evidenceCode", "EVD-014",
                                "samplingMethod", "DB-CardVault Backups"))))
                .andExpect(status().isCreated())
                .andReturn();
        long wpId = json.readTree(wpRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult wpOutcome = mvc.perform(post("/api/internal-audits/workpapers/" + wpId + "/result")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "result", "FAIL",
                                "targetAssetOrPolicy", "DB-CardVault"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workpaper.testResult").value("FAIL"))
                .andExpect(jsonPath("$.autoCreatedFinding.findingCode").value(org.hamcrest.Matchers.startsWith("FND-")))
                .andExpect(jsonPath("$.autoCreatedFinding.classification").value("MAJOR_NCR"))
                .andReturn();
        long findingId = json.readTree(wpOutcome.getResponse().getContentAsString())
                .get("autoCreatedFinding").get("id").asLong();

        // 3. Open CAP, save notes, export briefs, verify & close NCR
        mvc.perform(post("/api/internal-audits/findings/" + findingId + "/cap")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linkedCapCode").value(org.hamcrest.Matchers.startsWith("CAP-")))
                .andExpect(jsonPath("$.status").value("CAP_IN_PROGRESS"));

        mvc.perform(put("/api/internal-audits/findings/" + findingId)
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("auditorNotes", "Awaiting DBA verification"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.auditorNotes").value("Awaiting DBA verification"));

        // Overview, AI Readiness Scanner & Traceability
        mvc.perform(get("/api/internal-audits/overview").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activePlannedAudits").value(1))
                .andExpect(jsonPath("$.majorNcrOpen").value(1))
                .andExpect(jsonPath("$.controlsTestedCount").value(1));

        mvc.perform(get("/api/internal-audits/ai-readiness").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blockers.length()").value(1));

        mvc.perform(get("/api/internal-audits/traceability").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matrix.length()").value(1))
                .andExpect(jsonPath("$.governanceLog").isNotEmpty());

        // Markdown briefs & CSV export
        MvcResult auditMd = mvc.perform(get("/api/internal-audits/audits/" + auditId + "/brief")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/markdown"))
                .andReturn();
        assertThat(auditMd.getResponse().getContentAsString()).contains("Annual ISMS Internal Audit");

        MvcResult ncrMd = mvc.perform(get("/api/internal-audits/findings/" + findingId + "/brief")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(ncrMd.getResponse().getContentAsString()).contains("PCI-Req-3.4");

        mvc.perform(post("/api/internal-audits/findings/" + findingId + "/verify-close")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.closedAt").isNotEmpty());

        MvcResult csv = mvc.perform(get("/api/internal-audits/export").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andReturn();
        assertThat(csv.getResponse().getContentAsString()).contains("PCI-Req-3.4");

        mvc.perform(delete("/api/internal-audits/audits/" + auditId).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
    }
}
