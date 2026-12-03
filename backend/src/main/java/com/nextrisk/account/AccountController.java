package com.nextrisk.account;

import com.nextrisk.account.AccountDtos.AccountProfile;
import com.nextrisk.account.AccountDtos.NotificationFeed;
import com.nextrisk.account.AccountDtos.UpdateAccountRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Settings page and top-bar menus: every signed-in user manages only their own account here. */
@RestController
@Tag(name = "Account settings")
@SecurityRequirement(name = "bearerAuth")
public class AccountController {

    private final AccountService accounts;
    private final NotificationService notifications;

    public AccountController(AccountService accounts, NotificationService notifications) {
        this.accounts = accounts;
        this.notifications = notifications;
    }

    @GetMapping("/api/account")
    @Operation(summary = "My profile")
    public AccountProfile profile(@AuthenticationPrincipal Jwt jwt) {
        return accounts.profile(jwt.getSubject());
    }

    @PutMapping("/api/account")
    @Operation(summary = "Update my profile",
            description = "Name, phone, birthday, gender and country. Email and role are managed by an administrator.")
    public AccountProfile update(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateAccountRequest req) {
        return accounts.update(jwt.getSubject(), req);
    }

    @GetMapping("/api/account/avatar")
    @Operation(summary = "My profile photo", description = "404 when no photo is set.")
    public ResponseEntity<byte[]> avatar(@AuthenticationPrincipal Jwt jwt) {
        return accounts.avatar(jwt.getSubject())
                .map(a -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(a.getContentType()))
                        .cacheControl(CacheControl.noCache().cachePrivate())
                        .header("X-Content-Type-Options", "nosniff")
                        .body(a.getData()))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping(path = "/api/account/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload my profile photo", description = "PNG, JPEG or WebP, up to 2 MB.")
    public AccountProfile uploadAvatar(@AuthenticationPrincipal Jwt jwt, @RequestPart("file") MultipartFile file) {
        return accounts.replaceAvatar(jwt.getSubject(), file);
    }

    @DeleteMapping("/api/account/avatar")
    @Operation(summary = "Remove my profile photo")
    public ResponseEntity<Void> removeAvatar(@AuthenticationPrincipal Jwt jwt) {
        accounts.removeAvatar(jwt.getSubject());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/account/preferences")
    @Operation(summary = "My preferences",
            description = "Language, theme, accessibility, notification and AI-assistant settings.")
    public ResponseEntity<Preferences> preferences(@AuthenticationPrincipal Jwt jwt) {
        // Tells the browser whether these are saved choices or defaults, so a theme picked before the first
        // save (kept locally) is not overwritten by the default.
        return ResponseEntity.ok()
                .header("X-Preferences-Saved", String.valueOf(accounts.hasSavedPreferences(jwt.getSubject())))
                .body(accounts.preferences(jwt.getSubject()));
    }

    @PutMapping("/api/account/preferences")
    @Operation(summary = "Save my preferences")
    public Preferences savePreferences(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Preferences prefs) {
        return accounts.savePreferences(jwt.getSubject(), prefs);
    }

    @GetMapping("/api/notifications")
    @Operation(summary = "My notifications", description = "Newest first, with the number of unread ones.")
    public NotificationFeed notifications(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "20") int limit) {
        return notifications.feed(jwt.getSubject(), limit);
    }

    @PostMapping("/api/notifications/read-all")
    @Operation(summary = "Mark all my notifications as read")
    public NotificationFeed markAllRead(@AuthenticationPrincipal Jwt jwt) {
        return notifications.markAllRead(jwt.getSubject());
    }

    @PostMapping("/api/notifications/{id}/read")
    @Operation(summary = "Mark one notification as read")
    public NotificationFeed markRead(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return notifications.markRead(jwt.getSubject(), id);
    }
}
