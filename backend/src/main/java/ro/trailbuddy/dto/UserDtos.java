package ro.trailbuddy.dto;

import jakarta.validation.constraints.*;
import ro.trailbuddy.entity.*;

import java.time.Instant;
import java.util.List;

public final class UserDtos {
    private UserDtos() {}

    /** Paths handed out by the upload endpoint; anything else (e.g. third-party tracking URLs) is refused. */
    public static final String UPLOAD_PATTERN = "^/uploads/[a-f0-9-]{36}\\.(jpg|png|webp)$";

    public record RegisterRequest(
            @NotBlank @Pattern(regexp = "^[A-Za-z0-9_.]{3,30}$",
                    message = "must be 3-30 letters, digits, dots or underscores") String username,
            @NotBlank @Email @Size(max = 254) String email,
            // BCrypt only uses the first 72 bytes.
            @NotBlank @Size(min = 8, max = 72) String password,
            @NotBlank @Size(max = 80) String displayName) {}

    public record LoginRequest(@NotBlank String usernameOrEmail, @NotBlank String password) {}

    public record AuthResponse(String token, Instant expiresAt, MeDto user) {}

    public record UpdateProfileRequest(
            @NotBlank @Size(max = 80) String displayName,
            @Size(max = 500) String bio,
            @Size(max = 120) String homeLocation,
            @Pattern(regexp = UPLOAD_PATTERN, message = "must be an uploaded image") String avatarUrl) {}

    public record MeDto(Long id, String username, String email, String displayName, String bio, String avatarUrl,
                        String homeLocation, Role role, AccountStatus accountStatus, Instant restrictionUntil,
                        Instant banUntil, String banReason, Instant createdAt) {
        public static MeDto of(User u) {
            return new MeDto(u.getId(), u.getUsername(), u.getEmail(), u.getDisplayName(), u.getBio(),
                    u.getAvatarUrl(), u.getHomeLocation(), u.getRole(), u.getAccountStatus(),
                    u.getRestrictionUntil(), u.getBanUntil(), u.getBanReason(), u.getCreatedAt());
        }
    }

    public record UserSummary(Long id, String username, String displayName, String avatarUrl) {
        public static UserSummary of(User u) {
            return u == null ? null : new UserSummary(u.getId(), u.getUsername(), u.getDisplayName(), u.getAvatarUrl());
        }
    }

    public enum Relation { SELF, NONE, BUDDIES, REQUEST_SENT, REQUEST_RECEIVED }

    /** {@code role} and {@code accountStatus} are only filled in for moderators. */
    public record ProfileDto(UserSummary user, String bio, String homeLocation, Instant memberSince,
                             Relation relation, Long requestId, Role role, AccountStatus accountStatus) {}

    public record BuddyRequestDto(Long id, UserSummary user, Instant createdAt) {}

    public record BuddiesDto(List<UserSummary> buddies, List<BuddyRequestDto> incoming,
                             List<BuddyRequestDto> outgoing, List<UserSummary> blocked) {}

    public record NotificationDto(Long id, NotificationType type, String message, UserSummary actor,
                                  String referenceType, Long referenceId, boolean read, Instant createdAt) {
        public static NotificationDto of(Notification n) {
            return new NotificationDto(n.getId(), n.getType(), n.getMessage(), UserSummary.of(n.getActor()),
                    n.getReferenceType(), n.getReferenceId(), n.getReadAt() != null, n.getCreatedAt());
        }
    }

    public record NotificationsDto(long unread, PageDto<NotificationDto> page) {}
}
