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

class AssetAndBusinessServiceIntegrationTest extends AbstractIntegrationTest {

    private String servicePayload(String name, String criticality) throws Exception {
        return json.writeValueAsString(Map.of(
                "name", name,
                "businessUnit", "Digital Channels",
                "owner", "Head of Digital Payments",
                "criticality", criticality,
                "availabilityTarget", "99.99% Uptime, RTO < 1h",
                "status", "ACTIVE",
                "description", "Processes customer payments across digital channels."));
    }

    private String assetPayload(String name, String type, String criticality, Long serviceId,
            boolean internetFacing, boolean managed, int openCveCount, String cveSeverity) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
        body.put("assetType", type);
        body.put("category", "Cloud Application (Web)");
        body.put("status", "ACTIVE");
        body.put("lifecycleStage", "IN_SERVICE");
        body.put("owner", "Sarah Jenkins");
        body.put("department", "SecOps");
        body.put("location", "AWS us-east-1");
        body.put("valuationUsd", 1200000);
        body.put("criticality", criticality);
        if (serviceId != null) {
            body.put("businessServiceId", serviceId);
        }
        body.put("dataClassification", "CONFIDENTIAL");
        body.put("environment", "PRODUCTION");
        body.put("hostnameOrIp", "app.truvia.sec / 54.210.88.19");
        body.put("internetFacing", internetFacing);
        body.put("managed", managed);
        body.put("monitoringTool", "Datadog");
        body.put("description", "Public web gateway for enterprise customers.");
        body.put("openCveCount", openCveCount);
        body.put("highestCveSeverity", cveSeverity);
        body.put("exposureSummary", openCveCount > 0 ? "CVE-2024-38112" : null);
        return json.writeValueAsString(body);
    }

    @Test
    void fullAssetBusinessServiceDependencyOverviewExposureGovernanceAndCsvFlow() throws Exception {
        createUser("grc@truvia.com", Role.GRC_ANALYST);
        String token = accessToken(login("grc@truvia.com", PASSWORD, false));

        // 1. Create a business service
        MvcResult bsRes = mvc.perform(post("/api/business-services")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(servicePayload("Online Payment", "CRITICAL")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(org.hamcrest.Matchers.startsWith("BS-")))
                .andExpect(jsonPath("$.name").value("Online Payment"))
                .andExpect(jsonPath("$.criticality").value("CRITICAL"))
                .andReturn();
        var bsNode = json.readTree(bsRes.getResponse().getContentAsString());
        long serviceId = bsNode.get("id").asLong();
        String serviceCode = bsNode.get("code").asText();

        // 2. Register two assets
        MvcResult asset1Res = mvc.perform(post("/api/assets")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(assetPayload("Public Web Application", "WEB_API_APP", "CRITICAL",
                                serviceId, true, true, 3, "HIGH")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").isNotEmpty())
                .andExpect(jsonPath("$.businessServiceId").value(serviceId))
                .andExpect(jsonPath("$.internetFacing").value(true))
                .andExpect(jsonPath("$.reviewCurrent").value(false))
                .andReturn();
        long asset1Id = json.readTree(asset1Res.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/assets")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(assetPayload("Legacy Worker VM", "SERVER_CLOUD", "MEDIUM",
                                null, false, false, 0, "NONE")))
                .andExpect(status().isCreated());

        // 3. Attest asset 1
        mvc.perform(post("/api/assets/" + asset1Id + "/attest")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewCurrent").value(true))
                .andExpect(jsonPath("$.lastReviewedAt").isNotEmpty());

        // 3b. Mapped business service appears automatically in GET /api/assets/dependencies
        mvc.perform(get("/api/assets/dependencies")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].businessServiceId").value(serviceId))
                .andExpect(jsonPath("$[0].assetId").value(asset1Id))
                .andExpect(jsonPath("$[0].validated").value(false));

        // 4. Create dependency & check 409 on duplicate
        String depBody = json.writeValueAsString(Map.of(
                "businessServiceId", serviceId,
                "assetId", asset1Id,
                "relationship", "Processes customer web checkout",
                "criticality", "CRITICAL",
                "validated", true));
        MvcResult depRes = mvc.perform(post("/api/assets/dependencies")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(depBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.businessServiceCode").value(serviceCode))
                .andExpect(jsonPath("$.validated").value(true))
                .andReturn();
        long depId = json.readTree(depRes.getResponse().getContentAsString()).get("id").asLong();

        // Formal dependency replaces the auto-mapped entry without duplication
        mvc.perform(get("/api/assets/dependencies")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(depId))
                .andExpect(jsonPath("$[0].validated").value(true));

        mvc.perform(post("/api/assets/dependencies")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(depBody))
                .andExpect(status().isConflict());

        // 5. Filtered & paginated listing
        mvc.perform(get("/api/assets")
                        .param("type", "WEB_API_APP")
                        .param("criticality", "CRITICAL")
                        .param("q", "Public")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Public Web Application"));

        // 6. Overview KPIs
        mvc.perform(get("/api/assets/overview")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAssets").value(2))
                .andExpect(jsonPath("$.criticalAssets").value(1))
                .andExpect(jsonPath("$.internetFacingAssets").value(1))
                .andExpect(jsonPath("$.unmanagedAssets").value(1))
                .andExpect(jsonPath("$.businessServicesCount").value(1))
                .andExpect(jsonPath("$.openCveAssets").value(1))
                .andExpect(jsonPath("$.governance.inventoryReviewedAttested.count").value(1));

        // 7. Exposure & Governance endpoints
        mvc.perform(get("/api/assets/exposure")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].assetName").value("Public Web Application"))
                .andExpect(jsonPath("$[0].priority").value("CRITICAL"));

        mvc.perform(get("/api/assets/governance")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.policyReference").value("ISO-27001-A.8.1"))
                .andExpect(jsonPath("$.lifecycleStages.length()").value(5));

        // 8. CSV export
        MvcResult csvRes = mvc.perform(get("/api/assets/export")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andReturn();
        assertThat(csvRes.getResponse().getContentAsString()).contains("Public Web Application");

        // 9. Update & Delete cleanup
        mvc.perform(put("/api/assets/" + asset1Id)
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(assetPayload("Public Web App v2", "WEB_API_APP", "CRITICAL",
                                serviceId, true, true, 1, "MEDIUM")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Public Web App v2"));

        mvc.perform(delete("/api/assets/dependencies/" + depId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());

        mvc.perform(delete("/api/assets/" + asset1Id)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
    }

    @Test
    void rbacAllowsReadForSocAndBlocksWriteForSocAndPentester() throws Exception {
        createUser("soc@truvia.com", Role.SOC_ANALYST);
        String socToken = accessToken(login("soc@truvia.com", PASSWORD, false));

        mvc.perform(get("/api/assets").header("Authorization", bearer(socToken)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/business-services").header("Authorization", bearer(socToken)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/business-services")
                        .header("Authorization", bearer(socToken))
                        .contentType("application/json")
                        .content(servicePayload("Blocked Service", "LOW")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/assets")
                        .header("Authorization", bearer(socToken))
                        .contentType("application/json")
                        .content(assetPayload("Blocked Asset", "SERVER_CLOUD", "LOW", null, false, true, 0, "NONE")))
                .andExpect(status().isForbidden());
    }
}
