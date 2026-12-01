package com.nextrisk.admin;

import com.nextrisk.auth.entity.Role;
import com.nextrisk.auth.entity.User;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class AdminDtos {

    private AdminDtos() {
    }

    @Schema(description = "A user as shown in the admin console.")
    public record AdminUser(Long id, String fullName, String email, String role, List<String> roles, boolean enabled,
            Instant createdAt, Instant lastLoginAt, @Schema(description = "Latest sign-in or token refresh") Instant lastActiveAt,
            boolean usingInitialPassword, String phone, String country, LocalDate birthday, String gender) {

        public static AdminUser from(User u, Instant lastActiveAt) {
            return new AdminUser(u.getId(), u.getFullName(), u.getEmail(), u.primaryRole(),
                    u.getRoles().stream().map(Role::getName).sorted().toList(), u.isEnabled(), u.getCreatedAt(),
                    u.getLastLoginAt(), lastActiveAt != null ? lastActiveAt : u.getLastLoginAt(),
                    u.isUsingAdminSetPassword(), u.getPhone(), u.getCountry(), u.getBirthday(), u.getGender());
        }
    }

    public record RoleCount(String role, long count) {
    }

    @Schema(description = "Admin dashboard figures. *Previous* values are as of `days` ago.")
    public record AdminOverview(int days, long totalUsers, long totalUsersPrevious, long activeUsers, long inactiveUsers,
            int totalRoles, @Schema(description = "Accounts whose role assignment is not exactly one operational role")
            long rbacDrift, List<RoleCount> usersByRole, long addedToday,
            @Schema(description = "Of today's new accounts, how many have not signed in yet") long addedTodayPending,
            long addedThisWeek, List<String> rolesAddedThisWeek, long addedThisMonth, long addedLastMonth,
            List<AdminUser> recentUsers) {
    }

    public record AdminSession(String id, String device, String browser, String ipAddress, Instant startedAt,
            Instant lastActiveAt, boolean rememberMe) {
    }

    @Schema(description = "Signed-in time from session telemetry (sign-in to last token refresh, + one access-token lifetime).")
    public record WorkHours(long dailyMinutes, long dailyTargetMinutes, long weeklyMinutes, long weeklyTargetMinutes,
            long weeklyAverageMinutes, long monthlyMinutes, long monthlyTargetMinutes, int daysLoggedThisMonth) {
    }

    public record UserDetail(AdminUser user, Instant passwordChangedAt, List<AdminSession> sessions, WorkHours workHours) {
    }

    @Schema(description = "Admin edit of a user's profile and role.")
    public record UpdateUserRequest(
            @NotBlank(message = "Full name is required") @Size(min = 2, max = 120) String fullName,
            @NotBlank(message = "Email is required") @Size(max = 254) @Email(message = "Email must be a valid address")
            @Pattern(regexp = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$", message = "Email must be a valid address") String email,
            @Size(max = 40) String phone,
            @Size(max = 80) String country,
            @Past(message = "Birthday must be in the past") LocalDate birthday,
            @Pattern(regexp = "^(Male|Female|Prefer not to say)?$", message = "Gender must be Male, Female or Prefer not to say")
            String gender,
            @NotBlank(message = "Role is required") String role) {
    }

    public record ModuleState(String key, String label, boolean enabled) {
    }

    public record ModuleAccess(Long userId, String role, List<ModuleState> modules, int enabledCount, int total,
            Instant updatedAt, String updatedBy) {
    }

    public record ModuleAccessUpdate(@NotNull Map<String, Boolean> modules) {
    }

    public record MyModules(String role, List<String> disabled) {
    }
}
