package com.nextrisk.account;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.nextrisk.account.AccountDtos.AccountProfile;
import com.nextrisk.account.AccountDtos.UpdateAccountRequest;
import com.nextrisk.auth.entity.User;
import com.nextrisk.auth.repository.UserRepository;
import com.nextrisk.auth.service.AuthService;
import com.nextrisk.common.ApiException;
import java.io.IOException;
import java.time.Instant;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/** Self-service account settings: profile fields, profile photo and preferences. */
@Service
public class AccountService {

    static final long MAX_AVATAR_BYTES = 2L * 1024 * 1024;
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};

    private final UserRepository users;
    private final UserPreferenceRepository preferences;
    private final UserAvatarRepository avatars;
    private final ObjectMapper mapper;

    public AccountService(UserRepository users, UserPreferenceRepository preferences, UserAvatarRepository avatars,
            ObjectMapper mapper) {
        this.users = users;
        this.preferences = preferences;
        this.avatars = avatars;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public AccountProfile profile(String subject) {
        User u = user(subject);
        return AccountProfile.from(u, avatars.findUpdatedAt(u.getId()).orElse(null));
    }

    @Transactional
    public AccountProfile update(String subject, UpdateAccountRequest req) {
        User u = user(subject);
        String first = squash(req.firstName());
        String last = req.lastName() == null ? "" : squash(req.lastName());
        String full = last.isEmpty() ? first : first + " " + last;
        if (full.length() < 2) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Name must be at least 2 characters");
        }
        u.setFullName(full);
        u.setPhone(blankToNull(req.phone()));
        u.setCountry(blankToNull(req.country()));
        u.setBirthday(req.birthday());
        u.setGender(blankToNull(req.gender()));
        users.saveAndFlush(u);
        return AccountProfile.from(u, avatars.findUpdatedAt(u.getId()).orElse(null));
    }

    // ---------- Profile photo ----------

    @Transactional
    public AccountProfile replaceAvatar(String subject, MultipartFile file) {
        User u = user(subject);
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Choose an image to upload");
        }
        if (file.getSize() > MAX_AVATAR_BYTES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The photo must be 2 MB or smaller");
        }
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The photo could not be read");
        }
        // Trust the bytes, not the content type the browser sent.
        String type = imageType(data);
        if (type == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Use a PNG, JPEG or WebP image");
        }
        Instant now = Instant.now();
        UserAvatar avatar = avatars.findById(u.getId()).orElseGet(() -> new UserAvatar(u.getId()));
        avatar.replace(type, data, now);
        avatars.save(avatar);
        return AccountProfile.from(u, now);
    }

    @Transactional
    public void removeAvatar(String subject) {
        avatars.findById(AuthService.userIdFrom(subject)).ifPresent(avatars::delete);
    }

    @Transactional(readOnly = true)
    public Optional<UserAvatar> avatar(String subject) {
        return avatars.findById(AuthService.userIdFrom(subject));
    }

    static String imageType(byte[] d) {
        if (d.length >= 8 && Arrays.equals(Arrays.copyOf(d, 8), PNG)) {
            return "image/png";
        }
        if (d.length >= 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (d.length >= 12 && d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F'
                && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    // ---------- Preferences ----------

    @Transactional(readOnly = true)
    public Preferences preferences(String subject) {
        return preferencesOf(AuthService.userIdFrom(subject));
    }

    @Transactional(readOnly = true)
    public boolean hasSavedPreferences(String subject) {
        return preferences.existsById(AuthService.userIdFrom(subject));
    }

    /** Stored preferences merged over the defaults; a user without saved settings gets the defaults. */
    @Transactional(readOnly = true)
    public Preferences preferencesOf(long userId) {
        return preferences.findById(userId).map(p -> merge(p.getSettings())).orElseGet(Preferences::defaults);
    }

    @Transactional
    public Preferences savePreferences(String subject, Preferences prefs) {
        User u = user(subject);
        UserPreference row = preferences.findById(u.getId()).orElseGet(() -> new UserPreference(u.getId()));
        try {
            row.update(mapper.writeValueAsString(prefs), Instant.now());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
        preferences.save(row);
        return prefs;
    }

    private Preferences merge(String json) {
        try {
            ObjectNode base = mapper.valueToTree(Preferences.defaults());
            deepMerge(base, mapper.readTree(json));
            return mapper.treeToValue(base, Preferences.class);
        } catch (IOException | IllegalArgumentException e) {
            return Preferences.defaults();
        }
    }

    private static void deepMerge(ObjectNode base, JsonNode update) {
        if (update == null || !update.isObject()) {
            return;
        }
        Iterator<Map.Entry<String, JsonNode>> fields = update.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> f = fields.next();
            JsonNode current = base.get(f.getKey());
            if (current == null) {
                continue; // unknown or retired setting
            }
            if (current.isObject() && f.getValue().isObject()) {
                deepMerge((ObjectNode) current, f.getValue());
            } else if (current.getNodeType() == f.getValue().getNodeType()) {
                base.set(f.getKey(), f.getValue());
            }
        }
    }

    // ---------- helpers ----------

    private User user(String subject) {
        return users.findById(AuthService.userIdFrom(subject))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Account not found"));
    }

    private static String squash(String s) {
        return s.trim().replaceAll("\\s+", " ");
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
