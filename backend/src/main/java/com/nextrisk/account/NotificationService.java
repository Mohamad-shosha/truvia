package com.nextrisk.account;

import com.nextrisk.account.AccountDtos.NotificationFeed;
import com.nextrisk.account.AccountDtos.NotificationView;
import com.nextrisk.auth.entity.User;
import com.nextrisk.auth.repository.UserRepository;
import com.nextrisk.auth.service.AuthService;
import com.nextrisk.common.ApiException;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** In-app notification inbox. Sending joins the caller's transaction, so a rolled-back change notifies no one. */
@Service
public class NotificationService {

    private final NotificationRepository notifications;
    private final UserRepository users;
    private final AccountService accounts;

    public NotificationService(NotificationRepository notifications, UserRepository users, AccountService accounts) {
        this.notifications = notifications;
        this.users = users;
        this.accounts = accounts;
    }

    /** Notifies every enabled holder of one of {@code roles}, except {@code exceptUserId}. */
    @Transactional(propagation = Propagation.REQUIRED)
    public void notifyRoles(Collection<String> roles, Long exceptUserId, String category, String title, String body,
            String tag, String link) {
        for (User u : users.findEnabledWithAnyRole(roles)) {
            if (!Objects.equals(u.getId(), exceptUserId)) {
                notifyUser(u.getId(), category, title, body, tag, link);
            }
        }
    }

    /** Adds a notification unless the user switched that kind of alert off in Settings, Notifications tab. */
    @Transactional(propagation = Propagation.REQUIRED)
    public void notifyUser(Long userId, String category, String title, String body, String tag, String link) {
        if (userId == null) {
            return;
        }
        if (Notification.CRITICAL_RISK.equals(category) && !accounts.preferencesOf(userId).alerts().criticalRisk()) {
            return;
        }
        notifications.save(new Notification(userId, category, title, body, tag, link, Instant.now()));
    }

    @Transactional(readOnly = true)
    public NotificationFeed feed(String subject, int limit) {
        long id = AuthService.userIdFrom(subject);
        List<NotificationView> items = notifications
                .findByUserIdOrderByCreatedAtDescIdDesc(id, PageRequest.of(0, Math.max(1, Math.min(limit, 50))))
                .stream().map(NotificationView::from).toList();
        return new NotificationFeed(notifications.countByUserIdAndReadAtIsNull(id), items);
    }

    @Transactional
    public NotificationFeed markAllRead(String subject) {
        notifications.markAllRead(AuthService.userIdFrom(subject), Instant.now());
        return feed(subject, 20);
    }

    @Transactional
    public NotificationFeed markRead(String subject, long notificationId) {
        long id = AuthService.userIdFrom(subject);
        Notification n = notifications.findById(notificationId)
                .filter(x -> x.getUserId() == id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Notification not found"));
        n.markRead(Instant.now());
        notifications.flush();
        return feed(subject, 20);
    }
}
