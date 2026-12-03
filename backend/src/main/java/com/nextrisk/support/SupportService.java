package com.nextrisk.support;

import com.nextrisk.account.Notification;
import com.nextrisk.account.NotificationService;
import com.nextrisk.activity.ActivityService;
import com.nextrisk.auth.entity.Role;
import com.nextrisk.auth.entity.User;
import com.nextrisk.auth.repository.UserRepository;
import com.nextrisk.auth.service.AuthService;
import com.nextrisk.common.ApiException;
import com.nextrisk.support.SupportDtos.MessageView;
import com.nextrisk.support.SupportDtos.SupportInfo;
import com.nextrisk.support.SupportDtos.TicketView;
import com.nextrisk.support.SupportEntities.Channel;
import com.nextrisk.support.SupportEntities.Status;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Support tickets from the ticket form, the email form and live chat. Requesters see their own tickets;
 * administrators act as the support team: they see every ticket, reply and change status.
 */
@Service
public class SupportService {

    private static final Logger log = LoggerFactory.getLogger(SupportService.class);

    static final int MAX_FILES = 3;
    static final long MAX_TOTAL_BYTES = 25L * 1024 * 1024;
    /** Allowed attachment types by extension; the stored content type comes from this map, never the client. */
    static final Map<String, String> TYPES = Map.ofEntries(
            Map.entry("png", "image/png"), Map.entry("jpg", "image/jpeg"), Map.entry("jpeg", "image/jpeg"),
            Map.entry("gif", "image/gif"), Map.entry("webp", "image/webp"), Map.entry("pdf", "application/pdf"),
            Map.entry("csv", "text/csv"), Map.entry("txt", "text/plain"), Map.entry("log", "text/plain"),
            Map.entry("json", "application/json"), Map.entry("xml", "application/xml"),
            Map.entry("zip", "application/zip"),
            Map.entry("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
            Map.entry("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"));

    private final SupportTicketRepository tickets;
    private final SupportMessageRepository messages;
    private final SupportAttachmentRepository attachments;
    private final UserRepository users;
    private final ActivityService activity;
    private final NotificationService notifications;
    private final SupportInfo info;
    private final JavaMailSender mailSender;
    private final String mailFrom;

    public SupportService(SupportTicketRepository tickets, SupportMessageRepository messages,
            SupportAttachmentRepository attachments, UserRepository users, ActivityService activity,
            @Value("${nextrisk.support.email:support@truvia.com}") String email,
            @Value("${nextrisk.support.phone:+1 (800) 555-RISK}") String phone,
            @Value("${nextrisk.support.response-time:4-8 hours}") String responseTime,
            @Value("${nextrisk.support.ticket-sla:24h}") String ticketSla,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${nextrisk.support.mail-from:}") String mailFrom,
            ObjectProvider<JavaMailSender> mailSenders, NotificationService notifications) {
        this.tickets = tickets;
        this.messages = messages;
        this.attachments = attachments;
        this.users = users;
        this.activity = activity;
        this.notifications = notifications;
        // Outgoing email only when an SMTP host is actually configured.
        this.mailSender = mailHost == null || mailHost.isBlank() ? null : mailSenders.getIfAvailable();
        this.mailFrom = mailFrom == null || mailFrom.isBlank() ? email : mailFrom;
        this.info = new SupportInfo(email, phone, responseTime, ticketSla, this.mailSender != null);
    }

    public SupportInfo info() {
        return info;
    }

    @Transactional
    public TicketView create(String subject, Channel channel, String body, List<MultipartFile> files, String actorSubject) {
        User user = actor(actorSubject);
        String s = clean(subject, "Subject", 3, 150);
        String m = clean(body, "Message", 1, 5000);
        if (channel == null || channel == Channel.CHAT) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Channel must be TICKET or EMAIL");
        }
        List<MultipartFile> uploads = files == null ? List.of() : files.stream().filter(f -> f != null && !f.isEmpty()).toList();
        if (uploads.size() > MAX_FILES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Attach at most " + MAX_FILES + " files");
        }
        long total = uploads.stream().mapToLong(MultipartFile::getSize).sum();
        if (total > MAX_TOTAL_BYTES) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "Attachments are limited to 25MB in total");
        }
        Instant now = Instant.now();
        SupportTicket ticket = tickets.save(new SupportTicket(user, channel, s, now));
        messages.save(new SupportMessage(ticket, user.getId(), user.getFullName(), false, m, now));
        for (MultipartFile f : uploads) {
            String name = safeName(f.getOriginalFilename());
            String type = TYPES.get(extension(name));
            if (type == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "File type not allowed: " + name);
            }
            try {
                attachments.save(new SupportAttachment(ticket, name, type, f.getBytes(), now));
            } catch (IOException e) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Could not read file " + name);
            }
        }
        activity.record(user, "SUPPORT_TICKET", "Support ticket #" + ticket.getId() + " opened",
                (channel == Channel.EMAIL ? "Email: " : "Ticket: ") + s);
        notifySupport(ticket.getId(), s, m, user, uploads.size());
        notifications.notifyRoles(java.util.List.of(Role.ADMIN), user.getId(), Notification.SUPPORT,
                "New support ticket #" + ticket.getId(), user.getFullName() + ": " + s, "#" + ticket.getId(), "/support");
        return view(ticket);
    }

    @Transactional(readOnly = true)
    public List<TicketView> mine(String actorSubject) {
        long id = AuthService.userIdFrom(actorSubject);
        return tickets.findByUser_IdOrderByUpdatedAtDescIdDesc(id).stream()
                .filter(t -> t.getChannel() != Channel.CHAT).map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public List<TicketView> all(Status status) {
        return (status == null ? tickets.findAllByOrderByUpdatedAtDescIdDesc()
                : tickets.findByStatusOrderByUpdatedAtDescIdDesc(status)).stream().map(this::view).toList();
    }

    @Transactional
    public TicketView reply(long ticketId, String body, String actorSubject) {
        User user = actor(actorSubject);
        SupportTicket t = find(ticketId);
        boolean owner = t.getUser().getId().equals(user.getId());
        boolean admin = user.hasRole(Role.ADMIN);
        if (!owner && !admin) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Ticket not found");
        }
        boolean staff = admin && !owner;
        Instant now = Instant.now();
        messages.save(new SupportMessage(t, user.getId(), user.getFullName(), staff, clean(body, "Message", 1, 5000), now));
        t.touch(staff ? Status.ANSWERED : Status.OPEN, now);
        if (staff) {
            notifications.notifyUser(t.getUser().getId(), Notification.SUPPORT, "Support replied to ticket #" + t.getId(),
                    t.getSubject(), "#" + t.getId(), "/support");
        }
        return view(t);
    }

    @Transactional
    public TicketView setStatus(long ticketId, Status status, String actorSubject) {
        SupportTicket t = find(ticketId);
        t.touch(status, Instant.now());
        activity.record(actor(actorSubject), "SUPPORT_STATUS", "Support ticket #" + t.getId() + " " + status.name().toLowerCase(Locale.ROOT),
                t.getSubject());
        return view(t);
    }

    /** The requester's open live-chat conversation, or null when none exists yet. */
    @Transactional(readOnly = true)
    public TicketView chat(String actorSubject) {
        long id = AuthService.userIdFrom(actorSubject);
        return tickets.findFirstByUser_IdAndChannelAndStatusNotOrderByUpdatedAtDesc(id, Channel.CHAT, Status.CLOSED)
                .map(this::view).orElse(null);
    }

    @Transactional
    public TicketView postChat(String body, String actorSubject) {
        User user = actor(actorSubject);
        String m = clean(body, "Message", 1, 5000);
        Instant now = Instant.now();
        SupportTicket t = tickets.findFirstByUser_IdAndChannelAndStatusNotOrderByUpdatedAtDesc(user.getId(), Channel.CHAT, Status.CLOSED)
                .orElseGet(() -> tickets.save(new SupportTicket(user, Channel.CHAT,
                        "Live chat: " + (m.length() > 60 ? m.substring(0, 57) + "…" : m), now)));
        messages.save(new SupportMessage(t, user.getId(), user.getFullName(), false, m, now));
        t.touch(Status.OPEN, now);
        return view(t);
    }

    @Transactional(readOnly = true)
    public SupportAttachment attachment(long attachmentId, String actorSubject) {
        User user = actor(actorSubject);
        SupportAttachment a = attachments.findById(attachmentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Attachment not found"));
        if (!a.getTicket().getUser().getId().equals(user.getId()) && !user.hasRole(Role.ADMIN)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Attachment not found");
        }
        a.getData(); // load the bytes inside the transaction
        return a;
    }

    /** Emails the support address once the ticket is committed (no-op without SMTP; failures never lose the ticket). */
    private void notifySupport(Long id, String subject, String body, User user, int attachmentCount) {
        if (mailSender == null) {
            return;
        }
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setTo(info.email());
        msg.setFrom(mailFrom);
        msg.setReplyTo(user.getEmail());
        msg.setSubject("[TRUVIA #" + id + "] " + subject);
        String nl = System.lineSeparator();
        msg.setText("From: " + user.getFullName() + " <" + user.getEmail() + ">" + nl + nl + body
                + (attachmentCount > 0 ? nl + nl + "Attachments: " + attachmentCount + " (download them from the Support inbox)" : ""));
        Runnable send = () -> {
            try {
                mailSender.send(msg);
            } catch (RuntimeException e) {
                log.warn("Support email for ticket #{} could not be sent: {}", id, e.getMessage());
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send.run();
                }
            });
        } else {
            send.run();
        }
    }

    private TicketView view(SupportTicket t) {
        List<MessageView> thread = messages.findByTicket_IdOrderByCreatedAtAscIdAsc(t.getId()).stream()
                .map(m -> new MessageView(m.getId(), m.getAuthorName(), m.isStaff(), m.getBody(), m.getCreatedAt())).toList();
        return new TicketView(t.getId(), t.getChannel(), t.getSubject(), t.getStatus(), t.getCreatedAt(), t.getUpdatedAt(),
                t.getUser().getFullName(), t.getUser().getEmail(), thread, attachments.findViewsByTicket(t.getId()));
    }

    private SupportTicket find(long id) {
        return tickets.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Ticket not found"));
    }

    private User actor(String subject) {
        return users.findById(AuthService.userIdFrom(subject))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication is required"));
    }

    private static String clean(String value, String field, int min, int max) {
        String v = value == null ? "" : value.trim();
        if (v.length() < min) {
            throw new ApiException(HttpStatus.BAD_REQUEST, field + (min <= 1 ? " is required" : " must be at least " + min + " characters"));
        }
        if (v.length() > max) {
            throw new ApiException(HttpStatus.BAD_REQUEST, field + " is at most " + max + " characters");
        }
        return v;
    }

    static String safeName(String original) {
        String base = original == null ? "file" : original.replace('\\', '/');
        base = base.substring(base.lastIndexOf('/') + 1).replaceAll("[^A-Za-z0-9._ -]", "_").trim();
        if (base.isEmpty() || base.startsWith(".")) {
            base = "file" + base;
        }
        return base.length() > 200 ? base.substring(base.length() - 200) : base;
    }

    static String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
