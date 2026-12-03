package com.nextrisk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.nextrisk.auth.entity.Role;
import com.nextrisk.auth.entity.User;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

/** Settings page (profile, photo, preferences) and the top-bar notification inbox. */
class AccountSettingsIntegrationTest extends AbstractIntegrationTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13, 'I', 'H', 'D', 'R'};

    private String tokenFor(String email, String role) throws Exception {
        createUser(email, role);
        return accessToken(login(email, PASSWORD, false));
    }

    private static Map<String, Object> risk(String title, int rl, int ri) {
        Map<String, Object> body = new HashMap<>();
        body.put("title", title);
        body.put("description", "Test risk");
        body.put("category", "Cloud Security");
        body.put("businessService", "AWS Production Workloads");
        body.put("owner", "Cloud Security Architect");
        body.put("likelihood", 5);
        body.put("impact", 5);
        body.put("residualLikelihood", rl);
        body.put("residualImpact", ri);
        body.put("treatment", "MITIGATE");
        body.put("status", "OPEN");
        return body;
    }

    private JsonNode feed(String token) throws Exception {
        MvcResult r = mvc.perform(get("/api/notifications").header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(r.getResponse().getContentAsString());
    }

    @Test
    void userEditsOwnProfileButNotEmailOrRole() throws Exception {
        String token = tokenFor("grc@example.com", Role.GRC_ANALYST);
        mvc.perform(get("/api/account").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("grc@example.com"))
                .andExpect(jsonPath("$.avatarUpdatedAt").doesNotExist());

        Map<String, Object> body = new HashMap<>();
        body.put("firstName", "  Mohand ");
        body.put("lastName", "Gamal");
        body.put("phone", "+1 (555) 492-8819");
        body.put("country", "Egypt");
        body.put("birthday", "1988-03-14");
        body.put("gender", "Male");
        // Email and role are not part of the self-service request: sending them is rejected outright.
        body.put("email", "attacker@example.com");
        mvc.perform(put("/api/account").header("Authorization", bearer(token)).contentType("application/json")
                .content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
        body.remove("email");
        body.put("roles", new String[] {Role.ADMIN});
        mvc.perform(put("/api/account").header("Authorization", bearer(token)).contentType("application/json")
                .content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
        body.remove("roles");
        mvc.perform(put("/api/account").header("Authorization", bearer(token)).contentType("application/json")
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Mohand Gamal"))
                .andExpect(jsonPath("$.firstName").value("Mohand"))
                .andExpect(jsonPath("$.lastName").value("Gamal"))
                .andExpect(jsonPath("$.email").value("grc@example.com"))
                .andExpect(jsonPath("$.roles[0]").value(Role.GRC_ANALYST))
                .andExpect(jsonPath("$.country").value("Egypt"));

        User saved = users.findByEmail("grc@example.com").orElseThrow();
        assertThat(saved.getFullName()).isEqualTo("Mohand Gamal");
        assertThat(saved.getPhone()).isEqualTo("+1 (555) 492-8819");

        body.put("firstName", "");
        mvc.perform(put("/api/account").header("Authorization", bearer(token)).contentType("application/json")
                .content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
        body.put("firstName", "Mohand");
        body.put("birthday", "2999-01-01");
        mvc.perform(put("/api/account").header("Authorization", bearer(token)).contentType("application/json")
                .content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/account")).andExpect(status().isUnauthorized());
    }

    @Test
    void profilePhotoUploadServeAndRemove() throws Exception {
        String token = tokenFor("grc@example.com", Role.GRC_ANALYST);
        mvc.perform(get("/api/account/avatar").header("Authorization", bearer(token))).andExpect(status().isNotFound());

        MockMultipartHttpServletRequestBuilder upload = multipart("/api/account/avatar");
        upload.with(r -> {
            r.setMethod("PUT");
            return r;
        });
        mvc.perform(upload.file(new MockMultipartFile("file", "me.png", "image/png", PNG)).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUpdatedAt").exists());

        mvc.perform(get("/api/account/avatar").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(PNG));

        // A script renamed to .png is refused: the bytes decide, not the file name or declared type.
        MockMultipartHttpServletRequestBuilder fake = multipart("/api/account/avatar");
        fake.with(r -> {
            r.setMethod("PUT");
            return r;
        });
        mvc.perform(fake.file(new MockMultipartFile("file", "x.png", "image/png", "<script>alert(1)</script>".getBytes()))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest());

        mvc.perform(delete("/api/account/avatar").header("Authorization", bearer(token))).andExpect(status().isNoContent());
        mvc.perform(get("/api/account/avatar").header("Authorization", bearer(token))).andExpect(status().isNotFound());
    }

    @Test
    void preferencesHaveDefaultsAreValidatedAndPersist() throws Exception {
        String token = tokenFor("grc@example.com", Role.GRC_ANALYST);
        MvcResult r = mvc.perform(get("/api/account/preferences").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.theme").value("light"))
                .andExpect(jsonPath("$.alerts.criticalRisk").value(true))
                .andExpect(jsonPath("$.quietHours.from").value("22:00"))
                .andReturn();
        ObjectNode prefs = (ObjectNode) json.readTree(r.getResponse().getContentAsString());

        prefs.put("theme", "dark");
        prefs.put("fontSize", "large");
        prefs.put("reduceMotion", true);
        ((ObjectNode) prefs.get("alerts")).put("criticalRisk", false);
        ((ObjectNode) prefs.get("ai")).put("tone", "technical");
        mvc.perform(put("/api/account/preferences").header("Authorization", bearer(token)).contentType("application/json")
                        .content(prefs.toString()))
                .andExpect(status().isOk());

        mvc.perform(get("/api/account/preferences").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.theme").value("dark"))
                .andExpect(jsonPath("$.fontSize").value("large"))
                .andExpect(jsonPath("$.reduceMotion").value(true))
                .andExpect(jsonPath("$.alerts.criticalRisk").value(false))
                .andExpect(jsonPath("$.ai.tone").value("technical"));

        prefs.put("theme", "purple");
        mvc.perform(put("/api/account/preferences").header("Authorization", bearer(token)).contentType("application/json")
                .content(prefs.toString())).andExpect(status().isBadRequest());
        prefs.put("theme", "dark");
        ((ObjectNode) prefs.get("quietHours")).put("from", "25:00");
        mvc.perform(put("/api/account/preferences").header("Authorization", bearer(token)).contentType("application/json")
                .content(prefs.toString())).andExpect(status().isBadRequest());
    }

    @Test
    void storedPreferencesMissingNewFieldsFallBackToDefaults() throws Exception {
        User u = createUser("grc@example.com", Role.GRC_ANALYST);
        jdbc.update("INSERT INTO user_preferences (user_id, settings) VALUES (?, ?)", u.getId(),
                "{\"theme\":\"dark\",\"retired\":1,\"alerts\":{\"criticalRisk\":false}}");
        String token = accessToken(login("grc@example.com", PASSWORD, false));
        mvc.perform(get("/api/account/preferences").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.theme").value("dark"))
                .andExpect(jsonPath("$.alerts.criticalRisk").value(false))
                .andExpect(jsonPath("$.alerts.compliance").value(true))
                .andExpect(jsonPath("$.ai.responseLength").value("balanced"));
    }

    @Test
    void criticalRiskNotifiesRegisterReadersExceptTheAuthorAndRespectsTheirSwitch() throws Exception {
        String author = tokenFor("grc@example.com", Role.GRC_ANALYST);
        String ciso = tokenFor("ciso@example.com", Role.CISO);
        String soc = tokenFor("soc@example.com", Role.SOC_ANALYST);
        String pentester = tokenFor("pen@example.com", Role.PENTESTER);

        // SOC analyst switched critical alerts off.
        ObjectNode prefs = (ObjectNode) json.readTree(mvc.perform(get("/api/account/preferences")
                .header("Authorization", bearer(soc))).andReturn().getResponse().getContentAsString());
        ((ObjectNode) prefs.get("alerts")).put("criticalRisk", false);
        mvc.perform(put("/api/account/preferences").header("Authorization", bearer(soc)).contentType("application/json")
                .content(prefs.toString())).andExpect(status().isOk());

        // A medium residual risk notifies no one.
        mvc.perform(post("/api/risks").header("Authorization", bearer(author)).contentType("application/json")
                .content(json.writeValueAsString(risk("Medium one", 2, 3)))).andExpect(status().isCreated());
        assertThat(feed(ciso).get("unread").asLong()).isZero();

        MvcResult created = mvc.perform(post("/api/risks").header("Authorization", bearer(author)).contentType("application/json")
                        .content(json.writeValueAsString(risk("Ransomware on backups", 5, 4))))
                .andExpect(status().isCreated()).andReturn();
        String code = json.readTree(created.getResponse().getContentAsString()).get("code").asText();

        JsonNode cisoFeed = feed(ciso);
        assertThat(cisoFeed.get("unread").asLong()).isEqualTo(1);
        JsonNode item = cisoFeed.get("items").get(0);
        assertThat(item.get("category").asText()).isEqualTo("CRITICAL_RISK");
        assertThat(item.get("tag").asText()).isEqualTo(code);
        assertThat(item.get("title").asText()).contains(code).contains("Critical");
        assertThat(item.get("read").asBoolean()).isFalse();

        assertThat(feed(author).get("unread").asLong()).isZero();
        assertThat(feed(soc).get("unread").asLong()).isZero();
        assertThat(feed(pentester).get("unread").asLong()).isZero();

        mvc.perform(post("/api/notifications/read-all").header("Authorization", bearer(ciso)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unread").value(0))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].read").value(true));
    }

    @Test
    void notificationsArePrivateToTheirOwner() throws Exception {
        String admin = tokenFor("admin@example.com", Role.ADMIN);
        String grc = tokenFor("grc@example.com", Role.GRC_ANALYST);
        String other = tokenFor("other@example.com", Role.GRC_ANALYST);

        // Opening a ticket notifies administrators; an administrator's reply notifies the requester.
        MvcResult t = mvc.perform(multipart("/api/support/tickets").param("subject", "Heat map empty").param("message", "Details")
                .header("Authorization", bearer(grc))).andExpect(status().isCreated()).andReturn();
        long ticketId = json.readTree(t.getResponse().getContentAsString()).get("id").asLong();
        JsonNode adminFeed = feed(admin);
        assertThat(adminFeed.get("unread").asLong()).isEqualTo(1);
        assertThat(adminFeed.get("items").get(0).get("title").asText()).isEqualTo("New support ticket #" + ticketId);

        mvc.perform(post("/api/support/tickets/" + ticketId + "/messages").header("Authorization", bearer(admin))
                .contentType("application/json").content("{\"body\":\"Looking into it\"}")).andExpect(status().isOk());
        JsonNode grcFeed = feed(grc);
        assertThat(grcFeed.get("unread").asLong()).isEqualTo(1);
        long id = grcFeed.get("items").get(0).get("id").asLong();

        assertThat(feed(other).get("items").size()).isZero();
        mvc.perform(post("/api/notifications/" + id + "/read").header("Authorization", bearer(other)))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/notifications/" + id + "/read").header("Authorization", bearer(grc)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unread").value(0));
    }

    @Test
    void adminPasswordResetNotifiesTheUser() throws Exception {
        String admin = tokenFor("admin@example.com", Role.ADMIN);
        User grc = createUser("grc@example.com", Role.GRC_ANALYST);
        mvc.perform(post("/api/admin/users/" + grc.getId() + "/reset-password").header("Authorization", bearer(admin))
                .contentType("application/json").content("{\"newPassword\":\"Another-Pass-123!\"}")).andExpect(status().isOk());
        String token = accessToken(login("grc@example.com", "Another-Pass-123!", false));
        JsonNode f = feed(token);
        assertThat(f.get("unread").asLong()).isEqualTo(1);
        assertThat(f.get("items").get(0).get("category").asText()).isEqualTo("ACCOUNT");
        assertThat(f.get("items").get(0).get("link").asText()).isEqualTo("/settings?tab=security");
    }
}
