package com.nextrisk;

import com.nextrisk.auth.entity.Role;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ControlLibraryIntegrationTest extends AbstractIntegrationTest {

    @Test
    void fullControlLibraryCatalogSoaCrossFrameworkAttributesEvidenceAndCsvFlow() throws Exception {
        createUser("grc@truvia.com", Role.GRC_ANALYST);
        String token = accessToken(login("grc@truvia.com", PASSWORD, false));

        // 1. Add two Annex A controls
        Map<String, Object> c1 = new LinkedHashMap<>();
        c1.put("controlCode", "A.5.1");
        c1.put("title", "Policies for Information Security");
        c1.put("theme", "A5_ORGANIZATIONAL");
        c1.put("descriptionGuidance", "Information security policy shall be defined and approved by management.");
        c1.put("applicable", true);
        c1.put("justificationReason", "REGULATORY");
        c1.put("justificationNotes", "Mandatory ISMS foundation approved by Executive Board annually.");
        c1.put("implementationStatus", "IMPLEMENTED");
        c1.put("effectiveness", "EFFECTIVE");
        c1.put("owner", "CISO");
        c1.put("linkedRisks", "RSK-002");
        c1.put("linkedAssets", "GRC-Policy-Portal");
        c1.put("pciDssMapping", "Req 12.1");
        c1.put("nistCsfMapping", "GV.PO-01");
        c1.put("controlType", "PREVENTIVE");
        c1.put("infosecProperties", "C, I, A");
        c1.put("cybersecurityConcept", "IDENTIFY");
        c1.put("operationalCapability", "Governance");
        c1.put("securityDomain", "GOVERNANCE_ECOSYSTEM");

        MvcResult res1 = mvc.perform(post("/api/control-library/controls")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(c1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.controlCode").value("A.5.1"))
                .andReturn();
        long c1Id = json.readTree(res1.getResponse().getContentAsString()).get("id").asLong();

        Map<String, Object> c2 = new LinkedHashMap<>();
        c2.put("controlCode", "A.8.32");
        c2.put("title", "Change Management");
        c2.put("theme", "A8_TECHNOLOGICAL");
        c2.put("applicable", true);
        c2.put("justificationReason", "RISK_ASSESSMENT");
        c2.put("implementationStatus", "PARTIAL");
        c2.put("effectiveness", "PARTIALLY_EFFECTIVE");
        c2.put("owner", "DevSecOps");
        c2.put("pciDssMapping", "Req 6.5.1");
        c2.put("nistCsfMapping", "PR.PS-02");
        c2.put("controlType", "DETECTIVE");
        c2.put("cybersecurityConcept", "PROTECT");
        c2.put("securityDomain", "PROTECTION");

        MvcResult res2 = mvc.perform(post("/api/control-library/controls")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(c2)))
                .andExpect(status().isCreated())
                .andReturn();
        long c2Id = json.readTree(res2.getResponse().getContentAsString()).get("id").asLong();

        // 2. Attach evidence & create CAP task
        MvcResult evRes = mvc.perform(post("/api/control-library/controls/" + c1Id + "/evidence")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "documentName", "InfoSec_Master_Policy_v4.2.pdf",
                                "evidenceType", "POLICY",
                                "status", "VERIFIED"))))
                .andExpect(status().isCreated())
                .andReturn();
        long evId = json.readTree(evRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/control-library/controls/" + c2Id + "/cap")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linkedCapCode").value(org.hamcrest.Matchers.startsWith("CAP-")));

        mvc.perform(get("/api/control-library/controls/" + c1Id).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.control.evidenceCount").value(1))
                .andExpect(jsonPath("$.evidence.length()").value(1));

        // 3. Toggle SoA applicability live on c2 -> readiness jumps from 50% to 100%!
        mvc.perform(patch("/api/control-library/controls/" + c2Id + "/applicability")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "applicable", false,
                                "justificationReason", "NOT_APPLICABLE",
                                "justificationNotes", "Excluded pending Q4 migration"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.implementedReadinessPct").value(100))
                .andExpect(jsonPath("$.excludedCount").value(1));

        // 4. Overview, SoA, Cross-Framework, Attributes Matrix & Exports
        mvc.perform(get("/api/control-library/overview").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalControls").value(2))
                .andExpect(jsonPath("$.implementedCount").value(1))
                .andExpect(jsonPath("$.excludedCount").value(1))
                .andExpect(jsonPath("$.themes.length()").value(4));

        mvc.perform(get("/api/control-library/soa").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalControls").value(2))
                .andExpect(jsonPath("$.reasonCounts.REGULATORY").value(1));

        mvc.perform(get("/api/control-library/soa/summary").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicableCount").value(1))
                .andExpect(jsonPath("$.excludedCount").value(1))
                .andExpect(jsonPath("$.implementationRatePct").value(100));

        mvc.perform(get("/api/control-library/cross-framework").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].sharedEvidenceCount").value(1));

        mvc.perform(get("/api/control-library/attributes")
                        .param("controlType", "PREVENTIVE")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].controlCode").value("A.5.1"));

        MvcResult csv1 = mvc.perform(get("/api/control-library/export").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andReturn();
        assertThat(csv1.getResponse().getContentAsString()).contains("A.5.1").contains("Policies for Information Security");

        MvcResult csv2 = mvc.perform(get("/api/control-library/soa/export").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andReturn();
        assertThat(csv2.getResponse().getContentAsString()).contains("A.8.32").contains("NO");

        // Update & delete cleanup
        c1.put("title", "Policies for Information Security v2");
        mvc.perform(put("/api/control-library/controls/" + c1Id)
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(c1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Policies for Information Security v2"));

        mvc.perform(delete("/api/control-library/evidence/" + evId).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/control-library/controls/" + c1Id).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
    }
}
