package com.nextrisk.account;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Everything on the Settings page that is not part of the user record. Stored as JSON; fields missing from a
 * stored document take the defaults below, so new settings can be added without a migration.
 */
public record Preferences(
        @NotNull @Pattern(regexp = "en", message = "Only English is available") String language,
        @NotNull @Pattern(regexp = "YYYY-MM-DD|DD/MM/YYYY|MM/DD/YYYY|MMM D, YYYY", message = "Unknown date format") String dateFormat,
        @NotNull @Pattern(regexp = "small|default|large", message = "Font size must be small, default or large") String fontSize,
        @NotNull @Pattern(regexp = "light|dark|system", message = "Theme must be light, dark or system") String theme,
        boolean reduceMotion,
        boolean highContrast,
        @NotNull @Valid Alerts alerts,
        @NotNull @Valid QuietHours quietHours,
        @NotNull @Valid Ai ai) {

    /** Notification switches: in-app alerts, desktop/browser delivery and email digests. */
    public record Alerts(
            boolean criticalRisk,
            boolean newVulnerability,
            boolean compliance,
            boolean aiRemediation,
            boolean desktopPush,
            boolean audioCues,
            boolean badgeCounts,
            boolean weeklySummary,
            boolean incidentEmail,
            boolean boardReport,
            boolean pentestDigest) {
    }

    public record QuietHours(
            boolean enabled,
            @NotNull @Pattern(regexp = "([01]\\d|2[0-3]):[0-5]\\d", message = "Use HH:mm") String from,
            @NotNull @Pattern(regexp = "([01]\\d|2[0-3]):[0-5]\\d", message = "Use HH:mm") String to) {
    }

    public record Ai(
            @NotNull @Pattern(regexp = "concise|balanced|detailed", message = "Unknown response length") String responseLength,
            @NotNull @Pattern(regexp = "professional|friendly|technical", message = "Unknown tone") String tone,
            boolean showRemediation,
            boolean autoScroll,
            boolean autoSummarize) {
    }

    public static Preferences defaults() {
        return new Preferences("en", "YYYY-MM-DD", "default", "light", false, false,
                new Alerts(true, true, true, true, false, false, true, true, true, true, true),
                new QuietHours(false, "22:00", "07:00"),
                new Ai("balanced", "professional", true, true, true));
    }
}
