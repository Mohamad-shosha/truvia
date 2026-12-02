package com.nextrisk.support;

import com.nextrisk.support.SupportDtos.MessageRequest;
import com.nextrisk.support.SupportDtos.StatusRequest;
import com.nextrisk.support.SupportDtos.SupportInfo;
import com.nextrisk.support.SupportDtos.TicketView;
import com.nextrisk.support.SupportEntities.Channel;
import com.nextrisk.support.SupportEntities.Status;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Tag(name = "Support Center")
@SecurityRequirement(name = "bearerAuth")
public class SupportController {

    private final SupportService support;

    public SupportController(SupportService support) {
        this.support = support;
    }

    @GetMapping("/api/support/info")
    @Operation(summary = "Support contact details")
    public SupportInfo info() {
        return support.info();
    }

    @PostMapping(value = "/api/support/tickets", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Open a support ticket",
            description = "channel = TICKET (ticket form) or EMAIL (email form). Up to 3 attachments, 25MB in total; "
                    + "images, PDF, CSV, TXT/LOG, JSON, XML, ZIP, XLSX, DOCX.")
    @ApiResponse(responseCode = "201", description = "Created")
    @ApiResponse(responseCode = "400", description = "Validation failed or file type not allowed")
    @ApiResponse(responseCode = "413", description = "Attachments too large")
    public ResponseEntity<TicketView> create(@AuthenticationPrincipal Jwt jwt,
            @RequestParam String subject, @RequestParam String message,
            @RequestParam(defaultValue = "TICKET") Channel channel,
            @RequestPart(name = "files", required = false) List<MultipartFile> files) {
        return ResponseEntity.status(HttpStatus.CREATED).body(support.create(subject, channel, message, files, jwt.getSubject()));
    }

    @GetMapping("/api/support/tickets/mine")
    @Operation(summary = "My tickets with their conversation")
    public List<TicketView> mine(@AuthenticationPrincipal Jwt jwt) {
        return support.mine(jwt.getSubject());
    }

    @PostMapping("/api/support/tickets/{id}/messages")
    @Operation(summary = "Reply on a ticket", description = "The requester or an administrator (support team).")
    public TicketView reply(@AuthenticationPrincipal Jwt jwt, @PathVariable long id, @Valid @RequestBody MessageRequest req) {
        return support.reply(id, req.body(), jwt.getSubject());
    }

    @GetMapping("/api/support/chat")
    @Operation(summary = "My open live-chat conversation", description = "204 when none has been started.")
    public ResponseEntity<TicketView> chat(@AuthenticationPrincipal Jwt jwt) {
        TicketView chat = support.chat(jwt.getSubject());
        return chat == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(chat);
    }

    @PostMapping("/api/support/chat")
    @Operation(summary = "Send a live-chat message", description = "Starts a conversation on the first message.")
    public TicketView postChat(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody MessageRequest req) {
        return support.postChat(req.body(), jwt.getSubject());
    }

    @GetMapping("/api/support/attachments/{id}")
    @Operation(summary = "Download an attachment", description = "The requester or an administrator.")
    public ResponseEntity<byte[]> download(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        SupportAttachment a = support.attachment(id, jwt.getSubject());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(a.getFilename()).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(a.getContentType()))
                .body(a.getData());
    }

    @GetMapping("/api/support/tickets")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Support inbox (all tickets)", description = "ROLE_ADMIN. Optional status filter.")
    public List<TicketView> all(@RequestParam(required = false) Status status) {
        return support.all(status);
    }

    @PatchMapping("/api/support/tickets/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Change a ticket's status", description = "ROLE_ADMIN.")
    public TicketView setStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable long id, @Valid @RequestBody StatusRequest req) {
        return support.setStatus(id, req.status(), jwt.getSubject());
    }
}
