package com.nextrisk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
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

class PolicyLifecycleIntegrationTest extends AbstractIntegrationTest {

    private String loginAs(String email, String role) throws Exception {
        createUser(email, role);
        return accessToken(login(email, PASSWORD, false));
    }

    @Test
    void overviewAndRegisterSeedAndFilterProperly() throws Exception {
        String token = loginAs("grc.policy@truvia.io", Role.GRC_ANALYST);

        mvc.perform(get("/api/policies/overview").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPolicies").value(12))
                .andExpect(jsonPath("$.domainCount").value(5))
                .andExpect(jsonPath("$.publishedAndActive").value(8))
                .andExpect(jsonPath("$.pendingApproval").value(2))
                .andExpect(jsonPath("$.reviewOverdueOrExpiring").value(1))
                .andExpect(jsonPath("$.controlCoverage").value(100))
                .andExpect(jsonPath("$.lifecyclePipeline", hasSize(5)))
                .andExpect(jsonPath("$.attestationByDepartment", hasSize(5)))
                .andExpect(jsonPath("$.actionQueueAlerts", hasSize(3)));

        mvc.perform(get("/api/policies")
                        .param("category", "DATA_CRYPTO")
                        .param("framework", "PCI-DSS")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].policyCode").value("POL-005"));

        mvc.perform(get("/api/policies/traceability").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(12)))
                .andExpect(jsonPath("$[0].policyCode").value("POL-001"))
                .andExpect(jsonPath("$[0].isoControls[0]").value("ISO-A.5.1"));
    }

    @Test
    void fullPolicyCrudStageVersionPublishBriefAndExportFlow() throws Exception {
        String token = loginAs("ciso.policy@truvia.io", Role.CISO);

        Map<String, Object> createBody = Map.of(
                "title", "Cloud Security & Container Governance Policy",
                "category", "TECHNICAL_OPERATIONS",
                "reviewCadence", "ANNUAL",
                "owner", "Cloud Security Lead",
                "approver", "CISO",
                "mappedControls", "ISO-A.5.23, PCI-Req-12.8",
                "executiveSummary", "Defines container signing, Kubernetes RBAC, and cloud posture guardrails.",
                "keyClauses", List.of("Clause 1: Signed container images", "Clause 2: Zero public S3 buckets"));

        MvcResult created = mvc.perform(post("/api/policies")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(createBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.policyCode").value("POL-013"))
                .andExpect(jsonPath("$.version").value("v1.0"))
                .andExpect(jsonPath("$.lifecycleStage").value("DRAFT"))
                .andExpect(jsonPath("$.isoControls[0]").value("ISO-A.5.23"))
                .andExpect(jsonPath("$.pciRequirements[0]").value("PCI-Req-12.8"))
                .andExpect(jsonPath("$.revisions", hasSize(1)))
                .andReturn();

        long policyId = json.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        // Update policy
        Map<String, Object> updateBody = Map.of(
                "title", "Cloud & Kubernetes Security Policy",
                "category", "TECHNICAL_OPERATIONS",
                "reviewCadence", "SEMI_ANNUAL",
                "owner", "Cloud Security Lead",
                "approver", "CISO",
                "mappedControls", "ISO-A.5.23, ISO-A.8.25, PCI-Req-12.8",
                "executiveSummary", "Updated cloud and Kubernetes security governance baseline.");

        mvc.perform(put("/api/policies/" + policyId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(updateBody)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Cloud & Kubernetes Security Policy"))
                .andExpect(jsonPath("$.isoControls", hasSize(2)));

        // Interactive 5-step stage update
        mvc.perform(patch("/api/policies/" + policyId + "/stage")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("stage", "UNDER_REVIEW", "note", "Ready for GRC review"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lifecycleStage").value("UNDER_REVIEW"))
                .andExpect(jsonPath("$.workflowStep").value(2));

        // Publish minor version (+0.1 -> v1.1) and major version (+1.0 -> v2.0)
        mvc.perform(post("/api/policies/" + policyId + "/versions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("bumpType", "MINOR", "changelogNote", "Added PCI 3.5.1 clause"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value("v1.1"))
                .andExpect(jsonPath("$.revisions", hasSize(2)));

        mvc.perform(post("/api/policies/" + policyId + "/versions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("bumpType", "MAJOR", "changelogNote", "2027 Annual Board Edition"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value("v2.0"));

        // Approve & publish
        mvc.perform(post("/api/policies/" + policyId + "/approve-publish")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lifecycleStage").value("PUBLISHED"))
                .andExpect(jsonPath("$.workflowStep").value(4));

        // Download markdown brief
        mvc.perform(get("/api/policies/" + policyId + "/brief").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("pol-013-brief-v2.0.md")))
                .andExpect(content().string(containsString("# POL-013")))
                .andExpect(content().string(containsString("2027 Annual Board Edition")));

        // Policy reminder & CSV export
        mvc.perform(post("/api/policies/" + policyId + "/remind").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.target").value("POL-013"));

        mvc.perform(get("/api/policies/export").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("truvia-policy-register-")))
                .andExpect(content().string(containsString("POL-013")));

        // Delete created policy
        mvc.perform(delete("/api/policies/" + policyId).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    @Test
    void workflowsCampaignsAndAiGapCheckWorkEndToEnd() throws Exception {
        String token = loginAs("admin.policy@truvia.io", Role.ADMIN);

        // Tab 2: Workflows (4 active workflows seeded)
        MvcResult wfRes = mvc.perform(get("/api/policies/workflows").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andReturn();
        long draftPolicyId = json.readTree(wfRes.getResponse().getContentAsString()).get(3).get("policyId").asLong();

        // Advance workflow step 1 -> 2 (UNDER_REVIEW), then request revisions -> DRAFT (step 1)
        mvc.perform(post("/api/policies/" + draftPolicyId + "/workflow/advance")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("note", "Author completed draft"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStep").value(2))
                .andExpect(jsonPath("$.lifecycleStage").value("UNDER_REVIEW"));

        mvc.perform(post("/api/policies/" + draftPolicyId + "/workflow/request-revisions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("note", "Add Frankfurt DC badge audit clause"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStep").value(1))
                .andExpect(jsonPath("$.lifecycleStage").value("DRAFT"));

        // Tab 3: Campaigns (4 seeded -> create 5th -> send reminder)
        MvcResult listRes = mvc.perform(get("/api/policies").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        long pol1Id = json.readTree(listRes.getResponse().getContentAsString()).get("content").get(0).get("id").asLong();

        mvc.perform(get("/api/policies/campaigns").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)));

        MvcResult campRes = mvc.perform(post("/api/policies/campaigns")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "title", "Q1 2027 Acceptable Use & Data Handling Sign-Off",
                                "targetAudience", "All Employees (320)",
                                "dueDate", "2027-01-31",
                                "policyId", pol1Id))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.campaignCode").value("CMP-05"))
                .andExpect(jsonPath("$.audienceTotal").value(320))
                .andReturn();
        long campId = json.readTree(campRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/policies/campaigns/" + campId + "/remind").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remindersSent").value(1));

        // Modal: AI Policy Gap Check -> Create Draft Revision
        MvcResult gapRes = mvc.perform(get("/api/policies/ai-gap-check").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openGapCount").value(4))
                .andExpect(jsonPath("$.gaps", hasSize(4)))
                .andReturn();
        JsonNode firstGap = json.readTree(gapRes.getResponse().getContentAsString()).get("gaps").get(0);
        long gapId = firstGap.get("id").asLong();

        mvc.perform(post("/api/policies/ai-gap-check/" + gapId + "/draft-revision")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gap.status").value("DRAFT_CREATED"))
                .andExpect(jsonPath("$.policy.lifecycleStage").value("DRAFT"))
                .andExpect(jsonPath("$.policy.revisions.length()", greaterThanOrEqualTo(2)));

        // Verify RBAC: SOC Analyst can read but cannot write
        String socToken = loginAs("soc.policy@truvia.io", Role.SOC_ANALYST);
        mvc.perform(get("/api/policies/overview").header("Authorization", "Bearer " + socToken))
                .andExpect(status().isOk());
        mvc.perform(post("/api/policies")
                        .header("Authorization", "Bearer " + socToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "title", "Unauthorized Policy",
                                "category", "GOVERNANCE",
                                "owner", "SOC",
                                "approver", "CISO"))))
                .andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM governance_policies", Integer.class)).isEqualTo(12);
    }
}
