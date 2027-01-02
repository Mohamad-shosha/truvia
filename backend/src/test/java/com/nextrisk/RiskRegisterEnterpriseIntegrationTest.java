package com.nextrisk;

import com.nextrisk.auth.entity.Role;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RiskRegisterEnterpriseIntegrationTest extends AbstractIntegrationTest {

    @Test
    void fullEnterpriseRiskRegisterDetailCommentsAssignResolveAndAiCorrelationFlow() throws Exception {
        createUser("grc@truvia.com", Role.GRC_ANALYST);
        String token = accessToken(login("grc@truvia.com", PASSWORD, false));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", "Adversarial AI & Prompt Injection");
        body.put("description", "Direct jailbreak prompts bypass input moderation layers.");
        body.put("category", "Threat & AI Security");
        body.put("businessService", "Executive Communications & Finance");
        body.put("owner", "CISO / SecOps");
        body.put("likelihood", 4);
        body.put("impact", 4);
        body.put("residualLikelihood", 2);
        body.put("residualImpact", 3);
        body.put("treatment", "MITIGATE");
        body.put("status", "IN_PROGRESS");
        body.put("detectionSource", "AI Gateway Telemetry & WAF Anomaly Logs");
        body.put("threatSource", "External Cybercriminals");
        body.put("affectedAsset", "LLM Agent API & Customer Support Gateway");
        body.put("vulnerabilityRef", "CVE-2024-3888");
        body.put("existingControls", "WAF prompt pattern filters, LLM token rate limiting");
        body.put("controlEffectiveness", "PARTIALLY_EFFECTIVE");
        body.put("withinAppetite", false);
        body.put("estimatedFinancialExposure", 750000);
        body.put("actionPlanId", "PLN-2026-011");
        body.put("mitigationSummary", "Deploy NeMo Guardrails on inference ingress.");
        body.put("actionOwner", "Sara Al-Hassan");
        body.put("treatmentDueDate", "2026-06-30");
        body.put("reviewFrequency", "QUARTERLY");
        body.put("nextReviewDate", "2026-09-30");
        body.put("notes", "Targeting executive communications prior to Q3 board audit.");

        MvcResult created = mvc.perform(post("/api/risks")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.detectionSource").value("AI Gateway Telemetry & WAF Anomaly Logs"))
                .andExpect(jsonPath("$.controlEffectiveness").value("PARTIALLY_EFFECTIVE"))
                .andExpect(jsonPath("$.actionPlanId").value("PLN-2026-011"))
                .andExpect(jsonPath("$.reviewFrequency").value("QUARTERLY"))
                .andReturn();
        long riskId = json.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        // Paginated register with KPIs and filters
        mvc.perform(get("/api/risks/register")
                        .param("q", "Prompt")
                        .param("inherentLevel", "CRITICAL")
                        .param("status", "IN_PROGRESS")
                        .param("treatment", "MITIGATE")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kpis.totalTracked").value(1))
                .andExpect(jsonPath("$.kpis.criticalHighCount").value(1))
                .andExpect(jsonPath("$.kpis.inRemediationCount").value(1))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].affectedAsset").value("LLM Agent API & Customer Support Gateway"));

        // AI Automated Correlation (Attack Path Visualization nodes + AI Remediation Steps playbook)
        mvc.perform(get("/api/risks/ai-correlation")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.identifiedVectors").value(1))
                .andExpect(jsonPath("$.attackPaths[0].affectedAsset").value("LLM Agent API & Customer Support Gateway"))
                .andExpect(jsonPath("$.attackPaths[0].vectorNodes.length()").value(3))
                .andExpect(jsonPath("$.attackPaths[0].vectorNodes[2].role").value("TARGET"))
                .andExpect(jsonPath("$.attackPaths[0].remediationSteps.length()").value(3));

        // Apply Guidance button in AI Remediation Steps Modal
        mvc.perform(post("/api/risks/ai-correlation/" + riskId + "/apply-guidance")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.risk.id").value(riskId))
                .andExpect(jsonPath("$.appliedSteps.length()").value(3));

        // Add comment & view full detail
        mvc.perform(post("/api/risks/" + riskId + "/comments")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("body", "WAF rule deployed in staging for validation."))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.authorName").value("Test User"));

        mvc.perform(get("/api/risks/" + riskId + "/detail")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.risk.id").value(riskId))
                .andExpect(jsonPath("$.aiRecommendations").isNotEmpty())
                .andExpect(jsonPath("$.comments.length()").value(2));

        // Assign to Team & Mark as Resolved
        mvc.perform(patch("/api/risks/" + riskId + "/assign")
                        .header("Authorization", bearer(token))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("owner", "SecOps Team", "actionOwner", "Ahmed Ali"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.owner").value("SecOps Team"))
                .andExpect(jsonPath("$.actionOwner").value("Ahmed Ali"));

        mvc.perform(post("/api/risks/" + riskId + "/resolve")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.closedAt").isNotEmpty());
    }
}
