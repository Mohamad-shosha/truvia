package com.nextrisk.auth.service;

import com.nextrisk.account.Notification;
import com.nextrisk.account.NotificationService;
import com.nextrisk.activity.ActivityService;
import com.nextrisk.auth.dto.AdminUserResponse;
import com.nextrisk.auth.dto.AuthResponse;
import com.nextrisk.auth.dto.ChangePasswordRequest;
import com.nextrisk.auth.dto.CreateUserRequest;
import com.nextrisk.auth.dto.LoginRequest;
import com.nextrisk.auth.dto.ResetPasswordRequest;
import com.nextrisk.auth.dto.UserResponse;
import com.nextrisk.auth.entity.LoginEvent;
import com.nextrisk.auth.entity.Role;
import com.nextrisk.auth.entity.User;
import com.nextrisk.auth.repository.LoginEventRepository;
import com.nextrisk.auth.repository.RefreshTokenRepository;
import com.nextrisk.auth.repository.RoleRepository;
import com.nextrisk.auth.repository.UserRepository;
import com.nextrisk.common.ApiException;
import com.nextrisk.security.JwtService;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    /** Result of login/refresh: the JSON body plus the raw refresh token destined for the cookie. */
    public record Session(AuthResponse body, String refreshToken, boolean rememberMe) {
        @Override
        public String toString() {
            return "Session[user=" + body.user() + "]";
        }
    }

    private final UserRepository users;
    private final RoleRepository roles;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokens;
    private final LoginEventRepository loginEvents;
    private final ActivityService activity;
    private final NotificationService notifications;
    private final LoginAttemptLimiter loginLimiter;

    public AuthService(UserRepository users, RoleRepository roles, RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder, AuthenticationManager authenticationManager,
            JwtService jwtService, RefreshTokenService refreshTokens, LoginEventRepository loginEvents,
            ActivityService activity, LoginAttemptLimiter loginLimiter, NotificationService notifications) {
        this.users = users;
        this.roles = roles;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshTokens = refreshTokens;
        this.loginEvents = loginEvents;
        this.activity = activity;
        this.notifications = notifications;
        this.loginLimiter = loginLimiter;
    }

    private User actorOrNull(String subject) {
        return subject == null ? null : users.findById(userIdFrom(subject)).orElse(null);
    }

    /** Parses the JWT subject into a user id; any malformed subject is treated as an invalid token. */
    public static long userIdFrom(String subject) {
        try {
            return Long.parseLong(subject);
        } catch (NumberFormatException | NullPointerException e) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authentication is required or the token is invalid");
        }
    }

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    static String normalizeName(String name) {
        return name == null ? "" : name.trim().replaceAll("\\s+", " ");
    }

    @Transactional
    public Session login(LoginRequest request) {
        return login(request, null, null);
    }

    @Transactional
    public Session login(LoginRequest request, String ipAddress, String userAgent) {
        String email = normalizeEmail(request.email());
        loginLimiter.check(email, ipAddress);
        try {
            // Covers unknown user, wrong password and disabled accounts; all surface identically to the client.
            authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, request.password()));
        } catch (AuthenticationException e) {
            loginLimiter.recordFailure(email, ipAddress);
            log.info("Failed login attempt");
            throw new BadCredentialsException("Invalid email or password");
        }
        loginLimiter.recordSuccess(email);
        User user = users.findByEmail(email).orElseThrow(() -> new BadCredentialsException("Invalid email or password"));
        RefreshTokenService.Issued refresh = refreshTokens.issue(user, request.rememberMe());
        user.setLastLoginAt(Instant.now());
        loginEvents.save(new LoginEvent(user, request.rememberMe(), refresh.token().getFamilyId(), ipAddress, userAgent));
        log.info("User logged in (userId={})", user.getId());
        return new Session(buildResponse(user), refresh.rawToken(), request.rememberMe());
    }

    /** Rotates the refresh token and issues a new access token. */
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public Session refresh(String rawRefreshToken) {
        RefreshTokenService.Issued issued = refreshTokens.rotate(rawRefreshToken);
        loginEvents.touch(issued.token().getFamilyId(), Instant.now());
        User user = issued.token().getUser();
        return new Session(buildResponse(user), issued.rawToken(), issued.token().isRememberMe());
    }

    /** @return true when a server-side session was actually revoked. */
    public boolean logout(String rawRefreshToken) {
        return refreshTokens.revoke(rawRefreshToken);
    }

    @Transactional(readOnly = true)
    public UserResponse currentUser(String subject) {
        long id = userIdFrom(subject);
        User user = users.findById(id)
                .filter(User::isEnabled)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication is required or the token is invalid"));
        return UserResponse.from(user);
    }

    /**
     * Changes the password for the currently logged-in user and signs out every other session.
     * The session identified by {@code currentRefreshToken} (the caller's own) stays signed in; when it is
     * absent or unknown, all sessions are revoked.
     */
    @Transactional
    public void changePassword(String subject, ChangePasswordRequest request, String currentRefreshToken) {
        long id = userIdFrom(subject);
        User user = users.findById(id)
                .filter(User::isEnabled)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User not found or disabled"));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Current password does not match");
        }

        Instant now = Instant.now();
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setPasswordChangedAt(now);
        users.save(user);

        int revoked = refreshTokens.familyOf(currentRefreshToken)
                .map(family -> refreshTokenRepository.revokeAllForUserExceptFamily(user.getId(), family, now))
                .orElseGet(() -> refreshTokenRepository.revokeAllForUser(user.getId(), now));
        log.info("User password changed successfully (userId={}, otherSessionsRevoked={})", user.getId(), revoked);
    }

    /** Admin: creates a new user account with specified role. */
    @Transactional
    public AdminUserResponse createUserByAdmin(String actorSubject, CreateUserRequest request) {
        String email = normalizeEmail(request.email());
        if (users.existsByEmail(email)) {
            throw new EmailAlreadyExistsException();
        }

        String roleName = request.role().trim().toUpperCase(Locale.ROOT);
        if (!roleName.startsWith("ROLE_")) {
            roleName = "ROLE_" + roleName;
        }

        Role role = roles.findByName(roleName)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid role specified: " + request.role()));

        User user = new User(normalizeName(request.fullName()), email, passwordEncoder.encode(request.password()));
        user.getRoles().add(role);
        user.setPhone(blankToNull(request.phone()));
        user.setCountry(blankToNull(request.country()));
        user.setEnabled(request.enabled() == null || request.enabled());
        if (Boolean.FALSE.equals(request.requirePasswordReset())) {
            // The administrator chose not to require a reset: treat the initial password as the user's own.
            user.setPasswordChangedAt(Instant.now());
        }

        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new EmailAlreadyExistsException();
        }

        log.info("Admin created new user (userId={}, role={})", user.getId(), role.getName());
        User actor = actorOrNull(actorSubject);
        activity.record(actor, ActivityService.USER_CREATED,
                (actor == null ? "An administrator" : actor.getFullName()) + " added a new user: " + user.getFullName()
                        + " (" + com.nextrisk.admin.AdminConsoleService.label(role.getName()) + ")",
                "Account provisioned");
        return AdminUserResponse.from(user);
    }

    /** Admin: resets any user's password and revokes existing sessions for security. */
    @Transactional
    public void adminResetPassword(String actorSubject, Long userId, ResetPasswordRequest request) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found with id: " + userId));

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        // An administrator chose this password: the user is asked to replace it again.
        user.setPasswordChangedAt(null);
        users.save(user);

        // Revoke active refresh tokens for this user to force re-login
        refreshTokenRepository.revokeAllForUser(user.getId(), Instant.now());
        log.info("Admin reset password for user (userId={})", user.getId());
        activity.record(actorOrNull(actorSubject), ActivityService.USER_PASSWORD_RESET,
                "Password reset initiated for " + user.getFullName() + " ("
                        + com.nextrisk.admin.AdminConsoleService.label(user.primaryRole()) + ")",
                "All of the user's sessions were signed out");
        notifications.notifyUser(user.getId(), Notification.ACCOUNT, "Your password was reset by an administrator",
                "Choose a new private password in Settings, Security tab.", null, "/settings?tab=security");
    }

    /**
     * Admin: enables or disables an account. Disabling signs the user out everywhere.
     * Administrators cannot disable their own account, so at least one enabled administrator always remains.
     */
    @Transactional
    public AdminUserResponse setUserEnabled(String actorSubject, Long userId, boolean enabled) {
        long actorId = userIdFrom(actorSubject);
        User user = users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found with id: " + userId));
        if (!enabled && user.getId() == actorId) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot disable your own account");
        }
        user.setEnabled(enabled);
        users.save(user);
        if (!enabled) {
            refreshTokenRepository.revokeAllForUser(user.getId(), Instant.now());
        }
        log.info("Admin changed account status (userId={}, enabled={}, actorId={})", user.getId(), enabled, actorId);
        activity.record(actorOrNull(actorSubject), ActivityService.USER_STATUS,
                user.getFullName() + (enabled ? " enabled" : " disabled"),
                enabled ? "The account can sign in again" : "Signed out of every session");
        return AdminUserResponse.from(user);
    }

    /** Admin: list all users. */
    @Transactional(readOnly = true)
    public List<AdminUserResponse> listAllUsers() {
        return users.findAll().stream()
                .sorted(Comparator.comparing(User::getId))
                .map(AdminUserResponse::from)
                .toList();
    }

    static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private AuthResponse buildResponse(User user) {
        return new AuthResponse(jwtService.issueAccessToken(user), "Bearer", jwtService.expiresInSeconds(),
                UserResponse.from(user));
    }
}
