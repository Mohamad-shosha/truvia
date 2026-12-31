package com.nextrisk;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextrisk.auth.entity.Role;
import com.nextrisk.auth.entity.User;
import com.nextrisk.auth.repository.RoleRepository;
import com.nextrisk.auth.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AbstractIntegrationTest.CleanMigrationConfig.class)
public abstract class AbstractIntegrationTest {

    public static final String PASSWORD = "Str0ng-Passphrase-1";

    /** Proves a FRESH database initializes: wipe the test schema, then run all migrations. */
    @TestConfiguration
    static class CleanMigrationConfig {
        @Bean
        FlywayMigrationStrategy cleanMigrate() {
            return flyway -> {
                flyway.clean();
                flyway.migrate();
            };
        }
    }

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected JdbcTemplate jdbc;
    @Autowired protected UserRepository users;
    @Autowired protected RoleRepository roles;
    @Autowired protected PasswordEncoder encoder;
    @Autowired protected com.nextrisk.auth.service.LoginAttemptLimiter loginLimiter;

    @BeforeEach
    void cleanTables() {
        loginLimiter.reset();
        jdbc.update("DELETE FROM notifications");
        jdbc.update("DELETE FROM user_preferences");
        jdbc.update("DELETE FROM user_avatars");
        jdbc.update("DELETE FROM support_tickets");
        jdbc.update("DELETE FROM vulnerability_findings");
        jdbc.update("DELETE FROM third_party_vendors");
        jdbc.update("DELETE FROM risk_exceptions");
        jdbc.update("DELETE FROM remediation_cap_evidence");
        jdbc.update("DELETE FROM remediation_cap_milestones");
        jdbc.update("DELETE FROM remediation_caps");
        jdbc.update("DELETE FROM policy_ai_gaps");
        jdbc.update("DELETE FROM policy_attestation_campaigns");
        jdbc.update("DELETE FROM policy_revisions");
        jdbc.update("DELETE FROM governance_policies");
        jdbc.update("DELETE FROM audit_workpapers");
        jdbc.update("DELETE FROM audit_findings");
        jdbc.update("DELETE FROM internal_audits");
        jdbc.update("DELETE FROM evidence_collection_schedules");
        jdbc.update("DELETE FROM evidence_audit_trail");
        jdbc.update("DELETE FROM evidence_artifacts");
        jdbc.update("DELETE FROM ucm_cascade_correlations");
        jdbc.update("DELETE FROM ucm_shared_evidence");
        jdbc.update("DELETE FROM ucm_controls");
        jdbc.update("DELETE FROM annex_control_evidence");
        jdbc.update("DELETE FROM annex_controls");
        jdbc.update("DELETE FROM c_level_board_approvals");
        jdbc.update("DELETE FROM c_level_convergence_items");
        jdbc.update("DELETE FROM c_level_regulatory_postures");
        jdbc.update("DELETE FROM c_level_service_exposures");
        jdbc.update("DELETE FROM dashboard_recommendations");
        jdbc.update("DELETE FROM risk_matrix_config");
        jdbc.update("DELETE FROM compliance_ai_alerts");
        jdbc.update("DELETE FROM compliance_checklist_items");
        jdbc.update("DELETE FROM compliance_cross_mappings");
        jdbc.update("DELETE FROM compliance_evidence");
        jdbc.update("DELETE FROM compliance_controls");
        jdbc.update("DELETE FROM service_asset_dependencies");
        jdbc.update("DELETE FROM assets");
        jdbc.update("DELETE FROM business_services");
        jdbc.update("DELETE FROM risk_comments");
        jdbc.update("DELETE FROM risks");
        jdbc.update("DELETE FROM risk_snapshots");
        jdbc.update("DELETE FROM activity_events");
        jdbc.update("DELETE FROM refresh_tokens");
        jdbc.update("DELETE FROM login_events");
        jdbc.update("DELETE FROM user_roles");
        jdbc.update("DELETE FROM users");
    }

    protected User createUser(String email, String roleName, boolean enabled) {
        User user = new User("Test User", email, encoder.encode(PASSWORD));
        user.setEnabled(enabled);
        user.getRoles().add(roles.findByName(roleName).orElseThrow());
        return users.saveAndFlush(user);
    }

    protected User createUser(String email, String roleName) {
        return createUser(email, roleName, true);
    }

    protected MvcResult login(String email, String password, boolean remember) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", email, "password", password, "rememberMe", remember))))
                .andReturn();
    }

    protected String accessToken(MvcResult loginResult) throws Exception {
        JsonNode node = json.readTree(loginResult.getResponse().getContentAsString());
        return node.get("accessToken").asText();
    }

    protected Cookie refreshCookie(MvcResult result) {
        return result.getResponse().getCookie("nr_refresh");
    }

    protected static String bearer(String token) {
        return "Bearer " + token;
    }

    /** Status of POST /api/auth/refresh with the given cookie (200 when the session is still alive). */
    protected int refreshStatus(Cookie cookie) throws Exception {
        return mvc.perform(post("/api/auth/refresh").cookie(cookie).header("X-Requested-With", "XMLHttpRequest"))
                .andReturn().getResponse().getStatus();
    }

    protected static final String ADMIN = Role.ADMIN;
    protected static final String GRC = Role.GRC_ANALYST;
}
