package com.nextrisk.account;

import com.nextrisk.auth.entity.Role;
import com.nextrisk.auth.entity.User;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class AccountDtos {

    private AccountDtos() {
    }

    /** The signed-in user's own profile (Settings, Profile tab). */
    public record AccountProfile(Long id, String fullName, String firstName, String lastName, String email,
            List<String> roles, String phone, String country, LocalDate birthday, String gender,
            Instant passwordChangedAt, Instant lastLoginAt, Instant createdAt, Instant avatarUpdatedAt) {

        static AccountProfile from(User u, Instant avatarUpdatedAt) {
            String name = u.getFullName().trim();
            int space = name.indexOf(' ');
            return new AccountProfile(u.getId(), name, space < 0 ? name : name.substring(0, space),
                    space < 0 ? "" : name.substring(space + 1).trim(), u.getEmail(),
                    u.getRoles().stream().map(Role::getName).sorted().toList(), u.getPhone(), u.getCountry(),
                    u.getBirthday(), u.getGender(), u.getPasswordChangedAt(), u.getLastLoginAt(), u.getCreatedAt(),
                    avatarUpdatedAt);
        }
    }

    /** Fields a user may change about themselves. Email and role stay with the administrator. */
    public record UpdateAccountRequest(
            @NotBlank(message = "First name is required") @Size(max = 60, message = "First name is too long") String firstName,
            @Size(max = 60, message = "Last name is too long") String lastName,
            @Size(max = 40, message = "Phone number is too long")
            @Pattern(regexp = "^[0-9+()\\-. ]*$", message = "Phone number may contain digits, spaces and + ( ) - . only")
            String phone,
            @Size(max = 80, message = "Country is too long") String country,
            @Past(message = "Birthday must be in the past") LocalDate birthday,
            @Pattern(regexp = "^(Male|Female|Prefer not to say)?$", message = "Gender must be Male, Female or Prefer not to say")
            String gender) {
    }

    public record NotificationView(Long id, String category, String title, String body, String tag, String link,
            Instant createdAt, boolean read) {

        static NotificationView from(Notification n) {
            return new NotificationView(n.getId(), n.getCategory(), n.getTitle(), n.getBody(), n.getTag(), n.getLink(),
                    n.getCreatedAt(), n.getReadAt() != null);
        }
    }

    public record NotificationFeed(long unread, List<NotificationView> items) {
    }
}
