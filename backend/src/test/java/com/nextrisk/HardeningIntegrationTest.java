package com.nextrisk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nextrisk.auth.entity.Role;
import com.nextrisk.auth.entity.User;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

class HardeningIntegrationTest extends AbstractIntegrationTest {

    private MvcResult loginFrom(String ip, String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").header("X-Real-IP", ip).contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", email, "password", password, "rememberMe", false)))).andReturn();
    }

    @Test
    void accountIsLockedAfterFiveFailuresEvenWithTheRightPassword() throws Exception {
        createUser("grc@example.com", Role.GRC_ANALYST);
        for (int i = 0; i < 5; i++) {
            assertThat(loginFrom("198.51.100.1", "grc@example.com", "Wrong-password-1").getResponse().getStatus()).isEqualTo(401);
        }
        mvc.perform(post("/api/auth/login").header("X-Real-IP", "198.51.100.2").contentType("application/json")
                        .content(json.writeValueAsString(Map.of("email", "GRC@example.com", "password", PASSWORD, "rememberMe", false))))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.startsWith("Too many failed sign-in attempts")));
    }

    @Test
    void successfulSignInClearsTheAccountCounter() throws Exception {
        createUser("grc@example.com", Role.GRC_ANALYST);
        for (int i = 0; i < 4; i++) {
            loginFrom("198.51.100.1", "grc@example.com", "Wrong-password-1");
        }
        assertThat(loginFrom("198.51.100.1", "grc@example.com", PASSWORD).getResponse().getStatus()).isEqualTo(200);
        for (int i = 0; i < 4; i++) {
            assertThat(loginFrom("198.51.100.1", "grc@example.com", "Wrong-password-1").getResponse().getStatus()).isEqualTo(401);
        }
    }

    @Test
    void oneAddressCannotSprayManyAccounts() throws Exception {
        for (int i = 0; i < 20; i++) {
            assertThat(loginFrom("203.0.113.9", "user" + i + "@example.com", "Wrong-password-1").getResponse().getStatus()).isEqualTo(401);
        }
        assertThat(loginFrom("203.0.113.9", "another@example.com", "Wrong-password-1").getResponse().getStatus()).isEqualTo(429);
        assertThat(loginFrom("203.0.113.10", "another@example.com", "Wrong-password-1").getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void disablingAnAccountRevokesItsAccessTokenImmediately() throws Exception {
        User grc = createUser("grc@example.com", Role.GRC_ANALYST);
        String token = accessToken(login("grc@example.com", PASSWORD, false));
        mvc.perform(get("/api/risks").header("Authorization", bearer(token))).andExpect(status().isOk());

        grc.setEnabled(false);
        users.saveAndFlush(grc);

        mvc.perform(get("/api/risks").header("Authorization", bearer(token))).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/dashboard/me").header("Authorization", bearer(token))).andExpect(status().isUnauthorized());
    }

    @Test
    void aRoleChangeInvalidatesTokensIssuedWithTheOldRole() throws Exception {
        User user = createUser("ciso@example.com", Role.CISO);
        String token = accessToken(login("ciso@example.com", PASSWORD, false));
        mvc.perform(get("/api/dashboard/team").header("Authorization", bearer(token))).andExpect(status().isOk());

        user.getRoles().clear();
        user.getRoles().add(roles.findByName(Role.PENTESTER).orElseThrow());
        users.saveAndFlush(user);

        mvc.perform(get("/api/dashboard/team").header("Authorization", bearer(token))).andExpect(status().isUnauthorized());
        String fresh = accessToken(login("ciso@example.com", PASSWORD, false));
        mvc.perform(get("/api/dashboard/me").header("Authorization", bearer(fresh))).andExpect(status().isOk());
    }

    @Test
    void deletedAccountsTokenIsRejected() throws Exception {
        User grc = createUser("grc@example.com", Role.GRC_ANALYST);
        String token = accessToken(login("grc@example.com", PASSWORD, false));
        jdbc.update("DELETE FROM users WHERE id = ?", grc.getId());
        mvc.perform(get("/api/support/info").header("Authorization", bearer(token))).andExpect(status().isUnauthorized());
    }
}
