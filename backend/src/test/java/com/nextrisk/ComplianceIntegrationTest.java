package com.nextrisk;

import com.nextrisk.auth.entity.Role;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ComplianceIntegrationTest extends AbstractIntegrationTest {

    private String controlPayload(String code, String framework, String title, String domain,
            String status, String severity, String cve, String riskCode, String capCode, String targetDate)
            throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("controlCode", code);
        body.put("framework", framework);
        body.put("title", title);
        body.put("domain", domain);
        body.put("status", status);
        body.put("severity", severity);
        body.put("owner", "DevOps Lead");
        body.put("linkedRiskCode", riskCode);
        body.put("linkedCveId", cve);
        body.put("linkedAssets", "API-Payment-Srv");
        body.put("businessServiceName", "Online Checkout & Payment");
        body.put("gapDescription", "SQL Injection vulnerability violates secure coding standards.");
        if (capCode != null) body.put("capTaskCode", capCode);
        if (targetDate != null) body.put("targetClosureDate", targetDate);
        return json.writeValueAsString(body);
    }

    @Test
    void fullComplianceControlsEvidenceCrossMappingChecklistAiMapperAndCsvFlow() throws Exception {
        createUser("grc@truvia.com", Role.GRC_ANALYST);
        String token = accessToken(login("grc@truvia.com", PASSWORD, false));

        // 1. Create ISO 27001 & PCI-DSS controls + verify 409 on duplicate code
        MvcResult isoRes = mvc.perform(post("/api/compliance/controls")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(controlPayload("ISO-A.8.28", "ISO_27001_2022", "Secure Coding Practices",
                                "A.8 Technological", "COMPLIANT", "CRITICAL", "CVE-2024-3888", "RSK-001", null, null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.controlCode").value("ISO-A.8.28"))
                .andExpect(jsonPath("$.themeGroup").value("ISO_A8_TECHNOLOGICAL"))
                .andReturn();
        long isoId = json.readTree(isoRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/compliance/controls")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(controlPayload("ISO-A.8.28", "ISO_27001_2022", "Duplicate",
                                "A.8 Technological", "COMPLIANT", "LOW", null, null, null, null)))
                .andExpect(status().isConflict());

        MvcResult pciRes = mvc.perform(post("/api/compliance/controls")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(controlPayload("PCI-Req-6.2", "PCI_DSS_V4", "Bespoke & Custom Software Developed Securely",
                                "Req 6: Secure Systems", "NON_COMPLIANT", "CRITICAL", "CVE-2024-3888", "RSK-001",
                                null, "2026-12-20")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.themeGroup").value("PCI_REQ_5_6"))
                .andReturn();
        long pciId = json.readTree(pciRes.getResponse().getContentAsString()).get("id").asLong();

        // 2. Escalate PCI gap to CAP task
        mvc.perform(post("/api/compliance/controls/" + pciId + "/escalate-cap")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("capTaskCode", "CAP-014", "targetClosureDate", "2026-12-25"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capTaskCode").value("CAP-014"))
                .andExpect(jsonPath("$.targetClosureDate").value("2026-12-25"));

        // 3. Filter controls
        mvc.perform(get("/api/compliance/controls")
                        .param("framework", "PCI_DSS_V4")
                        .param("status", "NON_COMPLIANT")
                        .param("q", "Bespoke")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].controlCode").value("PCI-Req-6.2"));

        // 4. Attach evidence metadata + multipart file upload + download + verify
        MvcResult metaEv = mvc.perform(post("/api/compliance/controls/" + isoId + "/evidence")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "artifactName", "SAST_Pipeline_Report_Nov2026.pdf",
                                "verificationStatus", "PENDING_REVIEW"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationStatus").value("PENDING_REVIEW"))
                .andReturn();
        long metaEvId = json.readTree(metaEv.getResponse().getContentAsString()).get("id").asLong();

        MockMultipartFile pdfFile = new MockMultipartFile(
                "file", "AES256_AuditLog.pdf", "application/pdf", "%PDF-1.4 sample".getBytes(StandardCharsets.UTF_8));
        MvcResult upEv = mvc.perform(multipart("/api/compliance/evidence/upload")
                        .file(pdfFile)
                        .param("controlId", String.valueOf(pciId))
                        .param("artifactName", "AES256_KeyRotation_AuditLog_Q4.pdf")
                        .param("verificationStatus", "VERIFIED")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hasFile").value(true))
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"))
                .andReturn();
        long upEvId = json.readTree(upEv.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(get("/api/compliance/evidence/" + upEvId + "/download")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"));

        mvc.perform(patch("/api/compliance/evidence/" + metaEvId + "/status")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("verificationStatus", "VERIFIED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verifiedAt").isNotEmpty());

        // 5. Control detail includes evidence
        mvc.perform(get("/api/compliance/controls/" + isoId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.control.evidenceCount").value(1))
                .andExpect(jsonPath("$.evidence.length()").value(1));

        // 6. Cross-mapping CRUD
        MvcResult mapRes = mvc.perform(post("/api/compliance/cross-mappings")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "isoControlCode", "ISO-A.8.28",
                                "isoControlLabel", "ISO-A.8.28 (Secure Coding)",
                                "pciRequirementLabel", "PCI-Req-6.2 & 6.3",
                                "controlObjective", "Prevent injection flaws & enforce secure SDLC",
                                "sharedEvidenceArtifacts", "SAST/DAST Reports, Code Review Logs, WAF Rules",
                                "coverageStatus", "PARTIAL"))))
                .andExpect(status().isCreated())
                .andReturn();
        long mapId = json.readTree(mapRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(get("/api/compliance/cross-mappings")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMapped").value(1))
                .andExpect(jsonPath("$.partialCount").value(1));

        // 7. Audit Readiness Checklist create & toggle
        MvcResult chk1 = mvc.perform(post("/api/compliance/checklist")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "category", "PRE_AUDIT_PREPARATION",
                                "title", "Statement of Applicability (SoA) v2026 signed by CISO",
                                "displayOrder", 1))))
                .andExpect(status().isCreated())
                .andReturn();
        long chk1Id = json.readTree(chk1.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/compliance/checklist")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "category", "MANAGEMENT_REVIEW",
                                "title", "Q4 ISMS Management Review minutes approved",
                                "displayOrder", 1))))
                .andExpect(status().isCreated());

        mvc.perform(patch("/api/compliance/checklist/" + chk1Id)
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("completed", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overallReadinessPercentage").value(50))
                .andExpect(jsonPath("$.completedCount").value(1));

        mvc.perform(get("/api/compliance/checklist")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overallReadinessPercentage").value(50))
                .andExpect(jsonPath("$.categories.length()").value(4));

        // 8. Run AI Gap Mapper & verify Overview KPIs
        mvc.perform(post("/api/compliance/ai-gap-mapper/run")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scannedControls").value(2))
                .andExpect(jsonPath("$.generatedAlerts").value(3));

        mvc.perform(get("/api/compliance/overview")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overallComplianceScore").value(50))
                .andExpect(jsonPath("$.iso27001Score").value(100))
                .andExpect(jsonPath("$.pciDssScore").value(0))
                .andExpect(jsonPath("$.openComplianceGaps").value(1))
                .andExpect(jsonPath("$.activeRemediationCaps").value(1))
                .andExpect(jsonPath("$.verifiedEvidencePercentage").value(100))
                .andExpect(jsonPath("$.externalAuditReadinessScore").value(50))
                .andExpect(jsonPath("$.isoThemesReadiness.length()").value(4))
                .andExpect(jsonPath("$.pciRequirementsReadiness.length()").value(6))
                .andExpect(jsonPath("$.aiAlerts.length()").value(3));

        // 9. Open Gaps tab + Mark Remediated
        mvc.perform(get("/api/compliance/gaps")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeTasks").value(1))
                .andExpect(jsonPath("$.criticalCount").value(1));

        mvc.perform(post("/api/compliance/gaps/" + pciId + "/remediate")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLIANT"))
                .andExpect(jsonPath("$.remediatedAt").isNotEmpty());

        // 10. CSV Export
        MvcResult csvRes = mvc.perform(get("/api/compliance/export")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andReturn();
        assertThat(csvRes.getResponse().getContentAsString()).contains("ISO-A.8.28").contains("PCI-Req-6.2");

        // 11. Update & Delete cleanup
        mvc.perform(put("/api/compliance/controls/" + isoId)
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(controlPayload("ISO-A.8.28", "ISO_27001_2022", "Secure Coding Updated",
                                "A.8 Technological", "COMPLIANT", "HIGH", null, null, null, null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Secure Coding Updated"));

        mvc.perform(delete("/api/compliance/evidence/" + upEvId).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/compliance/cross-mappings/" + mapId).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/compliance/checklist/" + chk1Id).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/compliance/controls/" + isoId).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
    }

    @Test
    void rbacAllowsReadForSocAndBlocksWriteForSocAndAllForPentester() throws Exception {
        createUser("soc@truvia.com", Role.SOC_ANALYST);
        String socToken = accessToken(login("soc@truvia.com", PASSWORD, false));

        mvc.perform(get("/api/compliance/overview").header("Authorization", bearer(socToken)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/compliance/controls").header("Authorization", bearer(socToken)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/compliance/gaps").header("Authorization", bearer(socToken)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/compliance/controls")
                        .header("Authorization", bearer(socToken))
                        .contentType("application/json")
                        .content(controlPayload("ISO-A.5.1", "ISO_27001_2022", "Blocked",
                                "A.5 Organizational", "COMPLIANT", "LOW", null, null, null, null)))
                .andExpect(status().isForbidden());

        createUser("pentester@truvia.com", Role.PENTESTER);
        String penToken = accessToken(login("pentester@truvia.com", PASSWORD, false));
        mvc.perform(get("/api/compliance/overview").header("Authorization", bearer(penToken)))
                .andExpect(status().isForbidden());
    }
}
