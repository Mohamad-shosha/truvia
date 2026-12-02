package com.nextrisk.support;

import com.nextrisk.support.SupportEntities.Channel;
import com.nextrisk.support.SupportEntities.Status;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class SupportDtos {

    private SupportDtos() {
    }

    @Schema(description = "How to reach support. Configured per deployment (nextrisk.support.*).")
    public record SupportInfo(String email, String phone, String responseTime, String ticketSla,
            @Schema(description = "True when tickets are also delivered by email (SMTP configured)") boolean emailDelivery) {
    }

    public record AttachmentView(Long id, String filename, String contentType, long sizeBytes) {
    }

    public record MessageView(Long id, String authorName, boolean staff, String body, Instant createdAt) {
    }

    public record TicketView(Long id, Channel channel, String subject, Status status, Instant createdAt,
            Instant updatedAt, String requesterName, String requesterEmail, List<MessageView> messages,
            List<AttachmentView> attachments) {
    }

    public record MessageRequest(
            @NotBlank(message = "Message is required") @Size(max = 5000, message = "Message is at most 5000 characters")
            String body) {
    }

    public record StatusRequest(@NotNull(message = "Status is required") Status status) {
    }
}
