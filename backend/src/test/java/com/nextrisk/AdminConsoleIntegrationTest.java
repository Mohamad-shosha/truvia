package com.nextrisk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.nextrisk.auth.entity.Role;
import com.nextrisk.auth.entity.User;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

class AdminConsoleIntegrationTest extends AbstractIntegrationTest {

    private String adminToken() throws Exception {
        createUser("admin@example.com", Role.ADMIN);
        return accessToken(login("admin@example.com", PASSWORD, false));
    }

    private static Map<String, Object> profile(String name, String email, String role) {
        Map<String, Object> m = new HashMap<>();
        m.put("fullName", name);
        m.put("email", email);
        m.put("phone", "+1 (555) 492-8819");
        m.put("country", "Egypt");
        m.put("birthday", "1988-03-14");
        m.put("gender", "Male");
        m.put("role", role);
        return m;
    }

    @Test
    void everyConsoleEndpointIsAdminOnly() throws Exception {
        createUser("grc@example.com", Role.GRC_ANALYST);
        String grc = accessToken(login("grc@example.com", PASSWORD, false));
        for (String path : new String[] {"/api/admin/overview", "/api/admin/console/users", "/api/admin/roles",
                "/api/admin/console/users/1", "/api/admin/console/users/1/modules", "/api/admin/console/users/export"}) {
            mvc.perform(get(path).header("Authorization", bearer(grc))).andExpect(status().isForbidden());
        }
        mvc.perform(delete("/api/admin/console/users/1").header("Authorization", bearer(grc))).andExpect(status().isForbidden());
    }

    @Test
    void overviewCountsUsersRolesGrowthAndRecentAccounts() throws Exception {
        String admin = adminToken();
        createUser("grc1@example.com", Role.GRC_ANALYST);
        createUser("grc2@example.com", Role.GRC_ANALYST);
        createUser("it@example.com", Role.IT_MANAGER);
        createUser("exec@example.com", Role.EXEC_MGMT, false);
        jdbc.update("UPDATE users SET created_at = DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 60 DAY) WHERE email = 'grc2@example.com'");

        mvc.perform(get("/api/admin/overview?days=30").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").value(5))
                .andExpect(jsonPath("$.totalUsersPrevious").value(1))
                .andExpect(jsonPath("$.activeUsers").value(4))
                .andExpect(jsonPath("$.inactiveUsers").value(1))
                .andExpect(jsonPath("$.totalRoles").value(6))
                .andExpect(jsonPath("$.rbacDrift").value(0))
                .andExpect(jsonPath("$.usersByRole.length()").value(6))
                .andExpect(jsonPath("$.usersByRole[0].role").value("ROLE_GRC_ANALYST"))
                .andExpect(jsonPath("$.usersByRole[0].count").value(2))
                .andExpect(jsonPath("$.addedToday").value(4))
                .andExpect(jsonPath("$.addedTodayPending").value(3))
                .andExpect(jsonPath("$.recentUsers.length()").value(5))
                .andExpect(jsonPath("$.recentUsers[4].email").value("grc2@example.com"));

        mvc.perform(get("/api/admin/overview?days=14").header("Authorization", bearer(admin)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createWithProfileFieldsAndOptionsThenEditDetails() throws Exception {
        String admin = adminToken();
        Map<String, Object> body = new HashMap<>();
        body.put("fullName", "Elena Rostova");
        body.put("email", "elena@example.com");
        body.put("password", PASSWORD);
        body.put("role", Role.SOC_ANALYST);
        body.put("phone", "+1 (555) 019-2834");
        body.put("country", "United States");
        body.put("requirePasswordReset", false);
        body.put("enabled", false);
        MvcResult created = mvc.perform(post("/api/admin/users").header("Authorization", bearer(admin))
                        .contentType("application/json").content(json.writeValueAsString(body)))
                .andExpect(status().isCreated()).andReturn();
        long id = json.readTree(created.getResponse().getContentAsString()).get("id").asLong();
        User stored = users.findById(id).orElseThrow();
        assertThat(stored.getPhone()).isEqualTo("+1 (555) 019-2834");
        assertThat(stored.isEnabled()).isFalse();
        assertThat(stored.isUsingAdminSetPassword()).isFalse();

        mvc.perform(put("/api/admin/console/users/" + id).header("Authorization", bearer(admin))
                        .contentType("application/json")
                        .content(json.writeValueAsString(profile("Elena  Rostova", "Elena.R@Example.com", Role.GRC_ANALYST))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Elena Rostova"))
                .andExpect(jsonPath("$.email").value("elena.r@example.com"))
                .andExpect(jsonPath("$.role").value("ROLE_GRC_ANALYST"))
                .andExpect(jsonPath("$.birthday").value("1988-03-14"))
                .andExpect(jsonPath("$.gender").value("Male"))
                .andExpect(jsonPath("$.country").value("Egypt"));

        Map<String, Object> bad = profile("Elena", "elena.r@example.com", Role.GRC_ANALYST);
        bad.put("gender", "Robot");
        mvc.perform(put("/api/admin/console/users/" + id).header("Authorization", bearer(admin))
                        .contentType("application/json").content(json.writeValueAsString(bad)))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/console/users/" + id).header("Authorization", bearer(admin))
                        .contentType("application/json")
                        .content(json.writeValueAsString(profile("Elena", "admin@example.com", Role.GRC_ANALYST))))
                .andExpect(status().isConflict());
    }

    @Test
    void roleChangeSignsTheUserOutAndAdminCannotDemoteThemself() throws Exception {
        String admin = adminToken();
        User grc = createUser("grc@example.com", Role.GRC_ANALYST);
        var cookie = refreshCookie(login("grc@example.com", PASSWORD, false));

        mvc.perform(put("/api/admin/console/users/" + grc.getId()).header("Authorization", bearer(admin))
                        .contentType("application/json")
                        .content(json.writeValueAsString(profile("Test User", "grc@example.com", Role.CISO))))
                .andExpect(status().isOk());
        assertThat(refreshStatus(cookie)).isEqualTo(401);

        long adminId = users.findByEmail("admin@example.com").orElseThrow().getId();
        mvc.perform(put("/api/admin/console/users/" + adminId).header("Authorization", bearer(admin))
                        .contentType("application/json")
                        .content(json.writeValueAsString(profile("Admin", "admin@example.com", Role.GRC_ANALYST))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void detailShowsSessionsWithDeviceAndWorkingHours() throws Exception {
        String admin = adminToken();
        User grc = createUser("grc@example.com", Role.GRC_ANALYST);
        mvc.perform(post("/api/auth/login").contentType("application/json")
                .header("User-Agent", "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_4) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.6367.83 Safari/537.36")
                .header("X-Real-IP", "192.0.2.45")
                .content(json.writeValueAsString(Map.of("email", "grc@example.com", "password", PASSWORD, "rememberMe", false))))
                .andExpect(status().isOk());
        jdbc.update("UPDATE login_events SET created_at = DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 2 HOUR), "
                + "last_active_at = DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 30 MINUTE) WHERE user_id = ?", grc.getId());

        MvcResult r = mvc.perform(get("/api/admin/console/users/" + grc.getId()).header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value("grc@example.com"))
                .andExpect(jsonPath("$.sessions.length()").value(1))
                .andExpect(jsonPath("$.sessions[0].device").value("Mac"))
                .andExpect(jsonPath("$.sessions[0].browser").value("Chrome 124.0.6367.83"))
                .andExpect(jsonPath("$.sessions[0].ipAddress").value("192.0.2.45"))
                .andExpect(jsonPath("$.workHours.dailyTargetMinutes").value(480))
                .andReturn();
        JsonNode wh = json.readTree(r.getResponse().getContentAsString()).get("workHours");
        // 2h ago sign-in, last active 30 min ago + 15 min grace = 105 min (unless the window crosses midnight UTC)
        assertThat(wh.get("weeklyMinutes").asLong()).isBetween(100L, 106L);
        assertThat(wh.get("monthlyMinutes").asLong()).isGreaterThanOrEqualTo(wh.get("weeklyMinutes").asLong() > 0 ? 1 : 0);
    }

    @Test
    void adminCanSignOutAUsersSessionAndDeleteUsersButNotThemself() throws Exception {
        String admin = adminToken();
        User grc = createUser("grc@example.com", Role.GRC_ANALYST);
        var cookie = refreshCookie(login("grc@example.com", PASSWORD, false));
        String sessionId = json.readTree(mvc.perform(get("/api/admin/console/users/" + grc.getId())
                        .header("Authorization", bearer(admin))).andReturn().getResponse().getContentAsString())
                .get("sessions").get(0).get("id").asText();

        mvc.perform(delete("/api/admin/console/users/" + grc.getId() + "/sessions/" + sessionId)
                .header("Authorization", bearer(admin))).andExpect(status().isNoContent());
        assertThat(refreshStatus(cookie)).isEqualTo(401);

        mvc.perform(delete("/api/admin/console/users/" + grc.getId()).header("Authorization", bearer(admin)))
                .andExpect(status().isNoContent());
        assertThat(users.findById(grc.getId())).isEmpty();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM activity_events WHERE type = 'USER_DELETED'", Long.class)).isEqualTo(1);

        long adminId = users.findByEmail("admin@example.com").orElseThrow().getId();
        mvc.perform(delete("/api/admin/console/users/" + adminId).header("Authorization", bearer(admin)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void roleDirectoryAndPerUserModuleOverrides() throws Exception {
        String admin = adminToken();
        User grc = createUser("grc@example.com", Role.GRC_ANALYST);

        mvc.perform(get("/api/admin/roles").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$[0].title").value("GRC Analyst"))
                .andExpect(jsonPath("$[0].modules.length()").value(12))
                .andExpect(jsonPath("$[0].modules[1].key").value("risk-register"));

        mvc.perform(get("/api/admin/console/users/" + grc.getId() + "/modules").header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.enabledCount").value(12))
                .andExpect(jsonPath("$.total").value(12))
                .andExpect(jsonPath("$.updatedAt").isEmpty());

        mvc.perform(put("/api/admin/console/users/" + grc.getId() + "/modules").header("Authorization", bearer(admin))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("modules", Map.of("risk-register", false, "internal-audits", false)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabledCount").value(10))
                .andExpect(jsonPath("$.updatedBy").value("Test User"))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());

        mvc.perform(put("/api/admin/console/users/" + grc.getId() + "/modules").header("Authorization", bearer(admin))
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("modules", Map.of("live-threat-feed", false)))))
                .andExpect(status().isBadRequest());

        String grcToken = accessToken(login("grc@example.com", PASSWORD, false));
        mvc.perform(get("/api/me/modules").header("Authorization", bearer(grcToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ROLE_GRC_ANALYST"))
                .andExpect(jsonPath("$.disabled[0]").value("internal-audits"))
                .andExpect(jsonPath("$.disabled[1]").value("risk-register"));
    }

    @Test
    void usersListIncludesLastActivityAndExportIsCsv() throws Exception {
        String admin = adminToken();
        createUser("grc@example.com", Role.GRC_ANALYST);
        mvc.perform(get("/api/admin/console/users").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].lastActiveAt").isNotEmpty())
                .andExpect(jsonPath("$[1].lastActiveAt").isEmpty())
                .andExpect(jsonPath("$[1].role").value("ROLE_GRC_ANALYST"));
        MvcResult r = mvc.perform(get("/api/admin/console/users/export").header("Authorization", bearer(admin)))
                .andExpect(status().isOk()).andReturn();
        assertThat(r.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8))
                .contains("Name,Email,Role,Status").contains("\"grc@example.com\"").contains("GRC Analyst");
    }

    @Test
    void execManagementCanReadRisks() throws Exception {
        createUser("exec@example.com", Role.EXEC_MGMT);
        String exec = accessToken(login("exec@example.com", PASSWORD, false));
        mvc.perform(get("/api/risks/overview").header("Authorization", bearer(exec))).andExpect(status().isOk());
        mvc.perform(delete("/api/risks/1").header("Authorization", bearer(exec))).andExpect(status().isForbidden());
    }
}
