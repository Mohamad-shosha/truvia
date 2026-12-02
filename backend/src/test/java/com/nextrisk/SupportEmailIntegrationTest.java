package com.nextrisk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nextrisk.auth.entity.Role;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.TestPropertySource;

/** With an SMTP host configured, Support Center tickets are also emailed to the support address. */
@TestPropertySource(properties = {"spring.mail.host=smtp.test.invalid", "nextrisk.support.email=help@truvia.test"})
class SupportEmailIntegrationTest extends AbstractIntegrationTest {

    @MockBean
    JavaMailSender mailSender;

    @Test
    void ticketIsEmailedToSupportWithReplyToTheRequester() throws Exception {
        createUser("grc@example.com", Role.GRC_ANALYST);
        String token = accessToken(login("grc@example.com", PASSWORD, false));

        mvc.perform(get("/api/support/info").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.emailDelivery").value(true));

        mvc.perform(multipart("/api/support/tickets").param("subject", "Heat map empty").param("message", "No cells after import")
                        .param("channel", "EMAIL").header("Authorization", bearer(token)))
                .andExpect(status().isCreated());

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(sent.capture());
        SimpleMailMessage msg = sent.getValue();
        assertThat(msg.getTo()).containsExactly("help@truvia.test");
        assertThat(msg.getReplyTo()).isEqualTo("grc@example.com");
        assertThat(msg.getSubject()).matches("\\[TRUVIA #\\d+] Heat map empty");
        assertThat(msg.getText()).contains("No cells after import");
    }

    @Test
    void aMailFailureNeverLosesTheTicket() throws Exception {
        doThrow(new MailSendException("smtp down")).when(mailSender).send(any(SimpleMailMessage.class));
        createUser("grc@example.com", Role.GRC_ANALYST);
        String token = accessToken(login("grc@example.com", PASSWORD, false));

        mvc.perform(multipart("/api/support/tickets").param("subject", "Connector question").param("message", "Details")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM support_tickets", Long.class)).isEqualTo(1);
    }
}
