package com.nextrisk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.nextrisk.auth.entity.Role;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

class SupportIntegrationTest extends AbstractIntegrationTest {

    private String token(String email, String role) throws Exception {
        createUser(email, role);
        return accessToken(login(email, PASSWORD, false));
    }

    private JsonNode createTicket(String token, String channel, MockMultipartFile... files) throws Exception {
        MockMultipartHttpServletRequestBuilder req = multipart("/api/support/tickets");
        req.param("subject", "Nessus sync timeout").param("message", "Scanner stopped syncing").param("channel", channel);
        for (MockMultipartFile f : files) {
            req.file(f);
        }
        MvcResult r = mvc.perform(req.header("Authorization", bearer(token))).andExpect(status().isCreated()).andReturn();
        return json.readTree(r.getResponse().getContentAsString());
    }

    @Test
    void infoIsAvailableToSignedInUsersOnly() throws Exception {
        mvc.perform(get("/api/support/info")).andExpect(status().isUnauthorized());
        String t = token("grc@example.com", Role.GRC_ANALYST);
        mvc.perform(get("/api/support/info").header("Authorization", bearer(t)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("support@truvia.com"))
                .andExpect(jsonPath("$.phone").value("+1 (800) 555-RISK"))
                .andExpect(jsonPath("$.responseTime").value("4-8 hours"));
    }

    @Test
    void ticketWithAttachmentIsStoredAndDownloadableByOwnerOnly() throws Exception {
        String grc = token("grc@example.com", Role.GRC_ANALYST);
        JsonNode t = createTicket(grc, "EMAIL",
                new MockMultipartFile("files", "../../etc/scan log.csv", "text/html", "a,b\n1,2".getBytes()));
        assertThat(t.get("status").asText()).isEqualTo("OPEN");
        assertThat(t.get("channel").asText()).isEqualTo("EMAIL");
        assertThat(t.get("messages").get(0).get("body").asText()).isEqualTo("Scanner stopped syncing");
        JsonNode att = t.get("attachments").get(0);
        assertThat(att.get("filename").asText()).isEqualTo("scan log.csv");
        assertThat(att.get("contentType").asText()).isEqualTo("text/csv");

        mvc.perform(get("/api/support/attachments/" + att.get("id").asLong()).header("Authorization", bearer(grc)))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.startsWith("text/csv")));

        String other = token("soc@example.com", Role.SOC_ANALYST);
        mvc.perform(get("/api/support/attachments/" + att.get("id").asLong()).header("Authorization", bearer(other)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/support/tickets/mine").header("Authorization", bearer(other)))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void rejectsBadInputDisallowedFilesAndTooManyFiles() throws Exception {
        String grc = token("grc@example.com", Role.GRC_ANALYST);
        mvc.perform(multipart("/api/support/tickets").param("subject", "Hi").param("message", "x")
                .header("Authorization", bearer(grc))).andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/support/tickets").param("subject", "Valid subject").param("message", "x").param("channel", "CHAT")
                .header("Authorization", bearer(grc))).andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/support/tickets").file(new MockMultipartFile("files", "run.exe", "application/octet-stream", new byte[] {1}))
                .param("subject", "Valid subject").param("message", "x").header("Authorization", bearer(grc)))
                .andExpect(status().isBadRequest());
        MockMultipartHttpServletRequestBuilder req = multipart("/api/support/tickets");
        req.param("subject", "Valid subject").param("message", "x");
        for (int i = 0; i < 4; i++) {
            req.file(new MockMultipartFile("files", "f" + i + ".txt", "text/plain", "x".getBytes()));
        }
        mvc.perform(req.header("Authorization", bearer(grc))).andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM support_tickets", Long.class)).isZero();
    }

    @Test
    void conversationBetweenRequesterAndSupportTeam() throws Exception {
        String grc = token("grc@example.com", Role.GRC_ANALYST);
        String admin = token("admin@example.com", Role.ADMIN);
        long id = createTicket(grc, "TICKET").get("id").asLong();

        mvc.perform(post("/api/support/tickets/" + id + "/messages").header("Authorization", bearer(admin))
                        .contentType("application/json").content(json.writeValueAsString(Map.of("body", "Restart the connector"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ANSWERED"))
                .andExpect(jsonPath("$.messages[1].staff").value(true));

        mvc.perform(post("/api/support/tickets/" + id + "/messages").header("Authorization", bearer(grc))
                        .contentType("application/json").content(json.writeValueAsString(Map.of("body", "Still failing"))))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.messages[2].staff").value(false));

        String stranger = token("pen@example.com", Role.PENTESTER);
        mvc.perform(post("/api/support/tickets/" + id + "/messages").header("Authorization", bearer(stranger))
                        .contentType("application/json").content(json.writeValueAsString(Map.of("body", "hi"))))
                .andExpect(status().isNotFound());

        mvc.perform(get("/api/support/tickets").header("Authorization", bearer(grc))).andExpect(status().isForbidden());
        mvc.perform(get("/api/support/tickets?status=OPEN").header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].requesterEmail").value("grc@example.com"));
        mvc.perform(patch("/api/support/tickets/" + id + "/status").header("Authorization", bearer(admin))
                        .contentType("application/json").content("{\"status\":\"CLOSED\"}"))
                .andExpect(jsonPath("$.status").value("CLOSED"));
        mvc.perform(patch("/api/support/tickets/" + id + "/status").header("Authorization", bearer(grc))
                        .contentType("application/json").content("{\"status\":\"OPEN\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void liveChatKeepsOneOpenConversation() throws Exception {
        String soc = token("soc@example.com", Role.SOC_ANALYST);
        mvc.perform(get("/api/support/chat").header("Authorization", bearer(soc))).andExpect(status().isNoContent());
        mvc.perform(post("/api/support/chat").header("Authorization", bearer(soc)).contentType("application/json")
                        .content(json.writeValueAsString(Map.of("body", "Calibrate residual risk formula"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.channel").value("CHAT"))
                .andExpect(jsonPath("$.subject").value("Live chat: Calibrate residual risk formula"));
        mvc.perform(post("/api/support/chat").header("Authorization", bearer(soc)).contentType("application/json")
                        .content(json.writeValueAsString(Map.of("body", "Any update?"))))
                .andExpect(jsonPath("$.messages.length()").value(2));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM support_tickets", Long.class)).isEqualTo(1);
        mvc.perform(get("/api/support/tickets/mine").header("Authorization", bearer(soc)))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(post("/api/support/chat").header("Authorization", bearer(soc)).contentType("application/json")
                .content("{\"body\":\"   \"}")).andExpect(status().isBadRequest());
    }
}
