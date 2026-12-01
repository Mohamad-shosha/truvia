package com.nextrisk.admin;

/** Tiny user-agent summariser for the sessions list (device family and browser, no fingerprinting). */
public final class UserAgents {

    public record Client(String device, String browser) {
    }

    private UserAgents() {
    }

    public static Client describe(String ua) {
        if (ua == null || ua.isBlank()) {
            return new Client("Unknown device", "Unknown client");
        }
        String device;
        if (ua.contains("iPhone")) device = "iPhone";
        else if (ua.contains("iPad")) device = "iPad";
        else if (ua.contains("Android")) device = ua.contains("Mobile") ? "Android phone" : "Android tablet";
        else if (ua.contains("Macintosh") || ua.contains("Mac OS X")) device = "Mac";
        else if (ua.contains("Windows")) device = "Windows PC";
        else if (ua.contains("Linux")) device = "Linux PC";
        else device = "Unknown device";

        String browser;
        if (ua.contains("Edg/")) browser = "Edge " + version(ua, "Edg/");
        else if (ua.contains("OPR/")) browser = "Opera " + version(ua, "OPR/");
        else if (ua.contains("Firefox/")) browser = "Firefox " + version(ua, "Firefox/");
        else if (ua.contains("Chrome/")) browser = "Chrome " + version(ua, "Chrome/");
        else if (ua.contains("Safari/") && ua.contains("Version/")) browser = "Safari " + version(ua, "Version/");
        else if (ua.toLowerCase().contains("curl")) browser = "curl";
        else browser = "Unknown client";
        return new Client(device, browser.trim());
    }

    private static String version(String ua, String token) {
        int i = ua.indexOf(token) + token.length();
        int j = i;
        while (j < ua.length() && (Character.isDigit(ua.charAt(j)) || ua.charAt(j) == '.')) {
            j++;
        }
        return ua.substring(i, j);
    }
}
