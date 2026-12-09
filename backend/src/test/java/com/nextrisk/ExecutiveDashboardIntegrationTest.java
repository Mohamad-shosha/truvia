package com.nextrisk;

import com.nextrisk.auth.entity.Role;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ExecutiveDashboardIntegrationTest extends AbstractIntegrationTest {

    @Test
    void fullExecutiveDashboardMatrixCalibrationRecommendationsAndExportFlow() throws Exception {
        createUser("ciso@truvia.com", Role.CISO);
        String token = accessToken(login("ciso@truvia.com", PASSWORD, false));

        // 1. Seed a risk, an internet-facing CVE asset, and two compliance controls (1 compliant, 1 non-compliant)
        Map<String, Object> risk = new LinkedHashMap<>();
        risk.put("title", "AI-Driven Attacks & Deepfake Fraud");
        risk.put("description", "Targeted deepfake fraud against finance executives.");
        risk.put("category", "Threat & AI Security");
        risk.put("businessService", "Executive Communications & Finance");
        risk.put("owner", "CISO / SecOps");
        risk.put("likelihood", 5);
        risk.put("impact", 5);
        risk.put("residualLikelihood", 4);
        risk.put("residualImpact", 4);
        risk.put("treatment", "MITIGATE");
        risk.put("status", "IN_PROGRESS");
        mvc.perform(post("/api/risks")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(risk)))
                .andExpect(status().isCreated());

        Map<String, Object> asset = new LinkedHashMap<>();
        asset.put("name", "Server X Prod");
        asset.put("assetType", "SERVER_CLOUD");
        asset.put("category", "Linux Server");
        asset.put("status", "ACTIVE");
        asset.put("lifecycleStage", "IN_SERVICE");
        asset.put("criticality", "CRITICAL");
        asset.put("environment", "PRODUCTION");
        asset.put("internetFacing", true);
        asset.put("managed", false);
        asset.put("openCveCount", 2);
        asset.put("highestCveSeverity", "CRITICAL");
        mvc.perform(post("/api/assets")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(asset)))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/compliance/controls")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "controlCode", "ISO-A.8.28",
                                "framework", "ISO_27001_2022",
                                "title", "Secure Coding Practices",
                                "domain", "A.8 Technological",
                                "status", "COMPLIANT",
                                "severity", "HIGH"))))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/compliance/controls")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "controlCode", "PCI-Req-6.2",
                                "framework", "PCI_DSS_V4",
                                "title", "Bespoke Software Developed Securely",
                                "domain", "Req 6: Secure Systems",
                                "status", "NON_COMPLIANT",
                                "severity", "CRITICAL"))))
                .andExpect(status().isCreated());

        // 2. Generate AI Recommendations and Apply one
        MvcResult genRes = mvc.perform(post("/api/dashboard/recommendations/generate")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andReturn();
        long firstRecId = json.readTree(genRes.getResponse().getContentAsString()).get(0).get("id").asLong();
        long secondRecId = json.readTree(genRes.getResponse().getContentAsString()).get(1).get("id").asLong();

        mvc.perform(post("/api/dashboard/recommendations/" + firstRecId + "/apply")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPLIED"))
                .andExpect(jsonPath("$.appliedAt").isNotEmpty());

        mvc.perform(post("/api/dashboard/recommendations/" + secondRecId + "/dismiss")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISMISSED"));

        mvc.perform(get("/api/dashboard/recommendations")
                        .param("status", "PENDING")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // 3. Calibrate 5x5 Risk Assessment Formula & Matrix (and reject non-contiguous bands)
        mvc.perform(get("/api/dashboard/risk-matrix")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lowMax").value(4))
                .andExpect(jsonPath("$.criticalMin").value(15))
                .andExpect(jsonPath("$.cells.length()").value(25));

        mvc.perform(put("/api/dashboard/risk-matrix")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "lowMin", 1, "lowMax", 4,
                                "mediumMin", 6, "mediumMax", 9,
                                "highMin", 10, "highMax", 14,
                                "criticalMin", 15, "criticalMax", 25))))
                .andExpect(status().isBadRequest());

        mvc.perform(put("/api/dashboard/risk-matrix")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "lowMin", 1, "lowMax", 5,
                                "mediumMin", 6, "mediumMax", 10,
                                "highMin", 11, "highMax", 15,
                                "criticalMin", 16, "criticalMax", 25))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lowMax").value(5))
                .andExpect(jsonPath("$.criticalMin").value(16))
                .andExpect(jsonPath("$.updatedBy").value("Test User"));

        // 4. Unified Executive Dashboard endpoint
        mvc.perform(get("/api/dashboard/executive")
                        .param("days", "30")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days").value(30))
                .andExpect(jsonPath("$.totalRisks").value(1))
                .andExpect(jsonPath("$.highRisks").value(1))
                .andExpect(jsonPath("$.complianceScore").value(50))
                .andExpect(jsonPath("$.openIncidents").value(2))
                .andExpect(jsonPath("$.riskMatrix.criticalMin").value(16))
                .andExpect(jsonPath("$.controlEffectiveness.effective").value(1))
                .andExpect(jsonPath("$.controlEffectiveness.ineffective").value(1))
                .andExpect(jsonPath("$.topRisks.length()").value(1))
                .andExpect(jsonPath("$.aiRecommendations.length()").value(1))
                .andExpect(jsonPath("$.recentActivity").isNotEmpty());

        // 5. CSV Export
        MvcResult csvRes = mvc.perform(get("/api/dashboard/executive/export")
                        .param("days", "30")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andReturn();
        assertThat(csvRes.getResponse().getContentAsString())
                .contains("Total Active Risks")
                .contains("AI-Driven Attacks & Deepfake Fraud");
    }

    @Test
    void rbacAllowsExecutiveReadForExecMgmtAndBlocksMatrixWriteForSoc() throws Exception {
        createUser("exec@truvia.com", Role.EXEC_MGMT);
        String execToken = accessToken(login("exec@truvia.com", PASSWORD, false));
        mvc.perform(get("/api/dashboard/executive").header("Authorization", bearer(execToken)))
                .andExpect(status().isOk());

        createUser("soc@truvia.com", Role.SOC_ANALYST);
        String socToken = accessToken(login("soc@truvia.com", PASSWORD, false));
        mvc.perform(get("/api/dashboard/risk-matrix").header("Authorization", bearer(socToken)))
                .andExpect(status().isOk());
        mvc.perform(put("/api/dashboard/risk-matrix")
                        .header("Authorization", bearer(socToken))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "lowMin", 1, "lowMax", 4,
                                "mediumMin", 5, "mediumMax", 9,
                                "highMin", 10, "highMax", 14,
                                "criticalMin", 15, "criticalMax", 25))))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/dashboard/recommendations/generate").header("Authorization", bearer(socToken)))
                .andExpect(status().isForbidden());
    }
}
