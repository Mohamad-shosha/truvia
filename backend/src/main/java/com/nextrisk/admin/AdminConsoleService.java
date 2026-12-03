package com.nextrisk.admin;

import com.nextrisk.account.Notification;
import com.nextrisk.account.NotificationService;
import com.nextrisk.activity.ActivityService;
import com.nextrisk.admin.AdminDtos.AdminOverview;
import com.nextrisk.admin.AdminDtos.AdminSession;
import com.nextrisk.admin.AdminDtos.AdminUser;
import com.nextrisk.admin.AdminDtos.ModuleAccess;
import com.nextrisk.admin.AdminDtos.ModuleState;
import com.nextrisk.admin.AdminDtos.MyModules;
import com.nextrisk.admin.AdminDtos.RoleCount;
import com.nextrisk.admin.AdminDtos.UpdateUserRequest;
import com.nextrisk.admin.AdminDtos.UserDetail;
import com.nextrisk.admin.AdminDtos.WorkHours;
import com.nextrisk.auth.dto.SessionResponse;
import com.nextrisk.auth.entity.LoginEvent;
import com.nextrisk.auth.entity.Role;
import com.nextrisk.auth.entity.User;
import com.nextrisk.auth.repository.LoginEventRepository;
import com.nextrisk.auth.repository.RefreshTokenRepository;
import com.nextrisk.auth.repository.RoleRepository;
import com.nextrisk.auth.repository.UserRepository;
import com.nextrisk.auth.service.AuthService;
import com.nextrisk.auth.service.SessionService;
import com.nextrisk.common.ApiException;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Everything behind the admin console pages that is not plain account provisioning (see AuthService). */
@Service
public class AdminConsoleService {

    public static final List<Integer> PERIODS = List.of(7, 30, 90);
    /** One access-token lifetime: a session counts as active until this long after its last refresh. */
    static final Duration ACTIVITY_GRACE = Duration.ofMinutes(15);
    static final long DAILY_TARGET_MINUTES = 8 * 60;

    private final UserRepository users;
    private final RoleRepository roles;
    private final LoginEventRepository loginEvents;
    private final RefreshTokenRepository refreshTokens;
    private final SessionService sessions;
    private final ModuleOverrideRepository overrides;
    private final ActivityService activity;
    private final NotificationService notifications;

    public AdminConsoleService(UserRepository users, RoleRepository roles, LoginEventRepository loginEvents,
            RefreshTokenRepository refreshTokens, SessionService sessions, ModuleOverrideRepository overrides,
            ActivityService activity, NotificationService notifications) {
        this.users = users;
        this.roles = roles;
        this.loginEvents = loginEvents;
        this.refreshTokens = refreshTokens;
        this.sessions = sessions;
        this.overrides = overrides;
        this.activity = activity;
        this.notifications = notifications;
    }

    // ---------------------------------------------------------------- dashboard

    @Transactional(readOnly = true)
    public AdminOverview overview(int days) {
        if (!PERIODS.contains(days)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "days must be one of " + PERIODS);
        }
        Instant now = Instant.now();
        List<User> all = users.findAll();
        Map<Long, Instant> lastActive = lastActivity();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Instant todayStart = today.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant monthStart = today.withDayOfMonth(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant lastMonthStart = today.withDayOfMonth(1).minusMonths(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant periodStart = now.minus(Duration.ofDays(days));

        Map<String, Long> perRole = new HashMap<>();
        long drift = 0;
        long active = 0;
        long addedToday = 0, addedTodayPending = 0, addedWeek = 0, addedMonth = 0, addedLastMonth = 0, previous = 0;
        Set<String> rolesThisWeek = new LinkedHashSet<>();
        for (User u : all) {
            List<String> operational = u.getRoles().stream().map(Role::getName).filter(Role.OPERATIONAL::contains).toList();
            boolean isAdminOnly = u.hasRole(Role.ADMIN) && u.getRoles().size() == 1;
            if (!isAdminOnly && operational.size() != 1) {
                drift++;
            }
            operational.forEach(r -> perRole.merge(r, 1L, Long::sum));
            if (u.isEnabled()) active++;
            Instant c = u.getCreatedAt();
            if (c.isBefore(periodStart)) previous++;
            if (!c.isBefore(todayStart)) {
                addedToday++;
                if (u.getLastLoginAt() == null) addedTodayPending++;
            }
            if (!c.isBefore(weekStart)) {
                addedWeek++;
                operational.forEach(rolesThisWeek::add);
            }
            if (!c.isBefore(monthStart)) addedMonth++;
            if (!c.isBefore(lastMonthStart) && c.isBefore(monthStart)) addedLastMonth++;
        }
        List<RoleCount> byRole = Role.OPERATIONAL.stream().map(r -> new RoleCount(r, perRole.getOrDefault(r, 0L)))
                .sorted(Comparator.comparingLong(RoleCount::count).reversed()).toList();
        List<AdminUser> recent = all.stream().sorted(Comparator.comparing(User::getCreatedAt).reversed()
                        .thenComparing(User::getId, Comparator.reverseOrder()))
                .limit(8).map(u -> AdminUser.from(u, lastActive.get(u.getId()))).toList();
        return new AdminOverview(days, all.size(), previous, active, all.size() - active, Role.OPERATIONAL.size(), drift,
                byRole, addedToday, addedTodayPending, addedWeek, List.copyOf(rolesThisWeek), addedMonth, addedLastMonth,
                recent);
    }

    // ---------------------------------------------------------------- users

    @Transactional(readOnly = true)
    public List<AdminUser> listUsers() {
        Map<Long, Instant> lastActive = lastActivity();
        return users.findAll().stream().sorted(Comparator.comparing(User::getId))
                .map(u -> AdminUser.from(u, lastActive.get(u.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public UserDetail detail(long id) {
        User u = find(id);
        List<AdminSession> list = new ArrayList<>();
        for (SessionResponse s : sessions.listActive(id, null)) {
            LoginEvent e = loginEvents.findFirstByFamilyId(s.id()).orElse(null);
            UserAgents.Client client = UserAgents.describe(e == null ? null : e.getUserAgent());
            list.add(new AdminSession(s.id(), client.device(), client.browser(), e == null ? null : e.getIpAddress(),
                    s.startedAt(), s.lastActiveAt(), s.rememberMe()));
        }
        return new UserDetail(AdminUser.from(u, lastActivity().get(id)), u.getPasswordChangedAt(), list,
                workHours(id, Instant.now()));
    }

    @Transactional
    public AdminUser update(String actorSubject, long id, UpdateUserRequest req) {
        User u = find(id);
        String email = AuthService.normalizeEmail(req.email());
        if (!email.equals(u.getEmail()) && users.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists");
        }
        String roleName = normalizeRole(req.role());
        if (u.getId() == AuthService.userIdFrom(actorSubject) && u.hasRole(Role.ADMIN) && !Role.ADMIN.equals(roleName)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot remove the administrator role from your own account");
        }
        Role role = roles.findByName(roleName)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid role specified: " + req.role()));
        boolean roleChanged = !(u.getRoles().size() == 1 && u.hasRole(roleName));
        u.setFullName(req.fullName().trim().replaceAll("\\s+", " "));
        u.setEmail(email);
        u.setPhone(blankToNull(req.phone()));
        u.setCountry(blankToNull(req.country()));
        u.setBirthday(req.birthday());
        u.setGender(blankToNull(req.gender()));
        if (roleChanged) {
            u.getRoles().clear();
            u.getRoles().add(role);
            // Tokens carry roles: sign the user out so the new role applies at their next sign-in.
            refreshTokens.revokeAllForUser(u.getId(), Instant.now());
        }
        users.saveAndFlush(u);
        activity.record(actor(actorSubject), "USER_UPDATED", "Profile updated for " + u.getFullName(),
                roleChanged ? "Role changed to " + label(roleName) : "Personal information edited");
        if (roleChanged) {
            notifications.notifyUser(u.getId(), Notification.ACCOUNT, "Your role is now " + label(roleName),
                    "An administrator changed your role. Your workspace shows the modules of the new role.", null, "/dashboard");
        }
        return AdminUser.from(u, lastActivity().get(id));
    }

    @Transactional
    public void delete(String actorSubject, long id) {
        User u = find(id);
        if (u.getId() == AuthService.userIdFrom(actorSubject)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot delete your own account");
        }
        String name = u.getFullName();
        String role = label(u.primaryRole());
        users.delete(u);
        users.flush();
        activity.record(actor(actorSubject), "USER_DELETED", "Account deleted: " + name, "Platform role " + role);
    }

    @Transactional
    public void revokeSession(String actorSubject, long userId, String sessionId) {
        find(userId);
        sessions.revoke(userId, sessionId);
        activity.record(actor(actorSubject), "USER_SESSION", "Session signed out for user #" + userId,
                "Signed out by an administrator");
    }

    @Transactional(readOnly = true)
    public String exportCsv() {
        Map<Long, Instant> lastActive = lastActivity();
        StringBuilder out = new StringBuilder("Name,Email,Role,Status,Added,Last active,Phone,Country\r\n");
        for (User u : users.findAll().stream().sorted(Comparator.comparing(User::getId)).toList()) {
            Instant la = lastActive.getOrDefault(u.getId(), u.getLastLoginAt());
            out.append(String.join(",", csv(u.getFullName()), csv(u.getEmail()), csv(label(u.primaryRole())),
                    u.isEnabled() ? "Active" : "Inactive", u.getCreatedAt().toString(), la == null ? "" : la.toString(),
                    csv(u.getPhone()), csv(u.getCountry()))).append("\r\n");
        }
        return out.toString();
    }

    // ---------------------------------------------------------------- module visibility

    @Transactional(readOnly = true)
    public ModuleAccess moduleAccess(long userId) {
        User u = find(userId);
        return buildAccess(u, overrides.findByIdUserId(userId));
    }

    @Transactional
    public ModuleAccess updateModuleAccess(String actorSubject, long userId, Map<String, Boolean> requested) {
        User u = find(userId);
        User actor = actor(actorSubject);
        List<RoleCatalog.Module> modules = RoleCatalog.modulesFor(u.primaryRole());
        Set<String> known = modules.stream().map(RoleCatalog.Module::key).collect(Collectors.toSet());
        for (String key : requested.keySet()) {
            if (!known.contains(key)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Unknown module for this role: " + key);
            }
        }
        Instant now = Instant.now();
        String by = actor == null ? null : actor.getFullName();
        for (Map.Entry<String, Boolean> e : requested.entrySet()) {
            ModuleOverride.Key key = new ModuleOverride.Key(userId, e.getKey());
            ModuleOverride o = overrides.findById(key).orElseGet(() -> new ModuleOverride(key));
            o.set(Boolean.TRUE.equals(e.getValue()), now, by);
            overrides.save(o);
        }
        overrides.flush();
        ModuleAccess result = buildAccess(u, overrides.findByIdUserId(userId));
        activity.record(actor, "USER_MODULES", "Sidebar access updated for " + u.getFullName(),
                result.enabledCount() + " of " + result.total() + " modules enabled");
        notifications.notifyUser(u.getId(), Notification.ACCOUNT, "Your workspace access was updated",
                result.enabledCount() + " of " + result.total() + " modules are now available to you.", null, "/dashboard");
        return result;
    }

    @Transactional(readOnly = true)
    public MyModules myModules(long userId) {
        User u = find(userId);
        List<String> disabled = overrides.findByIdUserId(userId).stream().filter(o -> !o.isEnabled())
                .map(o -> o.getId().getModuleKey()).sorted().toList();
        return new MyModules(u.primaryRole(), disabled);
    }

    private static ModuleAccess buildAccess(User u, List<ModuleOverride> rows) {
        Map<String, ModuleOverride> byKey = rows.stream().collect(Collectors.toMap(o -> o.getId().getModuleKey(), o -> o));
        List<ModuleState> states = RoleCatalog.modulesFor(u.primaryRole()).stream()
                .map(m -> new ModuleState(m.key(), m.label(), !byKey.containsKey(m.key()) || byKey.get(m.key()).isEnabled()))
                .toList();
        ModuleOverride latest = rows.stream().max(Comparator.comparing(ModuleOverride::getUpdatedAt)).orElse(null);
        int enabled = (int) states.stream().filter(ModuleState::enabled).count();
        return new ModuleAccess(u.getId(), u.primaryRole(), states, enabled, states.size(),
                latest == null ? null : latest.getUpdatedAt(), latest == null ? null : latest.getUpdatedBy());
    }

    // ---------------------------------------------------------------- working hours

    /** Merged signed-in intervals (concurrent sessions are not double counted), summed per window. */
    WorkHours workHours(long userId, Instant now) {
        LocalDate today = LocalDate.ofInstant(now, ZoneOffset.UTC);
        Instant dayStart = today.atStartOfDay(ZoneOffset.UTC).toInstant();
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        Instant weekStart = monday.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant monthStart = today.withDayOfMonth(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant prevWeeksStart = monday.minusWeeks(4).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant from = prevWeeksStart.isBefore(monthStart) ? prevWeeksStart : monthStart;

        List<Instant[]> spans = new ArrayList<>();
        for (LoginEvent e : loginEvents.findSessionsSince(userId, from)) {
            Instant start = e.getCreatedAt();
            Instant last = e.getLastActiveAt() == null || e.getLastActiveAt().isBefore(start) ? start : e.getLastActiveAt();
            Instant end = last.plus(ACTIVITY_GRACE);
            if (end.isAfter(now)) end = now;
            if (end.isAfter(start)) spans.add(new Instant[] {start, end});
        }
        spans.sort(Comparator.comparing(a -> a[0]));
        List<Instant[]> merged = new ArrayList<>();
        for (Instant[] s : spans) {
            if (!merged.isEmpty() && !s[0].isAfter(merged.get(merged.size() - 1)[1])) {
                Instant[] lastSpan = merged.get(merged.size() - 1);
                if (s[1].isAfter(lastSpan[1])) lastSpan[1] = s[1];
            } else {
                merged.add(new Instant[] {s[0], s[1]});
            }
        }
        long daily = minutes(merged, dayStart, now);
        long weekly = minutes(merged, weekStart, now);
        long monthly = minutes(merged, monthStart, now);
        long previousWeeks = minutes(merged, prevWeeksStart, weekStart);
        Set<LocalDate> days = new HashSet<>();
        for (Instant[] s : merged) {
            for (LocalDate d = LocalDate.ofInstant(s[0], ZoneOffset.UTC); !d.isAfter(LocalDate.ofInstant(s[1], ZoneOffset.UTC)); d = d.plusDays(1)) {
                if (!d.isBefore(today.withDayOfMonth(1))) days.add(d);
            }
        }
        int weekdays = 0;
        for (LocalDate d = today.withDayOfMonth(1); d.getMonth() == today.getMonth(); d = d.plusDays(1)) {
            if (d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY) weekdays++;
        }
        return new WorkHours(daily, DAILY_TARGET_MINUTES, weekly, DAILY_TARGET_MINUTES * 5, previousWeeks / 4,
                monthly, DAILY_TARGET_MINUTES * weekdays, days.size());
    }

    private static long minutes(List<Instant[]> spans, Instant from, Instant to) {
        long total = 0;
        for (Instant[] s : spans) {
            Instant a = s[0].isAfter(from) ? s[0] : from;
            Instant b = s[1].isBefore(to) ? s[1] : to;
            if (b.isAfter(a)) total += Duration.between(a, b).toMinutes();
        }
        return total;
    }

    // ---------------------------------------------------------------- helpers

    private Map<Long, Instant> lastActivity() {
        Map<Long, Instant> map = new HashMap<>();
        for (Object[] row : loginEvents.lastActivityPerUser()) {
            map.put((Long) row[0], (Instant) row[1]);
        }
        return map;
    }

    private User find(long id) {
        return users.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found with id: " + id));
    }

    private User actor(String subject) {
        return subject == null ? null : users.findById(AuthService.userIdFrom(subject)).orElse(null);
    }

    static String normalizeRole(String role) {
        String r = role == null ? "" : role.trim().toUpperCase(Locale.ROOT);
        return r.startsWith("ROLE_") ? r : "ROLE_" + r;
    }

    public static String label(String role) {
        if (role == null) return "None";
        return RoleCatalog.of(role).map(d -> d.role().equals(Role.CISO) ? "CISO" : d.title())
                .orElse(Role.ADMIN.equals(role) ? "Administrator" : role);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String csv(String v) {
        if (v == null) return "";
        String s = !v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0 ? "'" + v : v;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
