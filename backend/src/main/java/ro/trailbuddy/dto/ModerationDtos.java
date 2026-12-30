package ro.trailbuddy.dto;

import jakarta.validation.constraints.*;
import ro.trailbuddy.dto.UserDtos.UserSummary;
import ro.trailbuddy.entity.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class ModerationDtos {
    private ModerationDtos() {}

    public record ReasonRequest(@NotBlank @Size(max = 500) String reason) {}

    public record TimedSanctionRequest(@NotBlank @Size(max = 500) String reason, @NotNull @Min(1) Integer days) {}

    public record AppealRequest(@NotNull Long actionId, @NotBlank @Size(max = 2000) String message) {}

    public record ResolveAppealRequest(@NotNull Boolean overturn, @Size(max = 1000) String note) {}

    public record RoleRequest(@NotNull Role role) {}

    public record ConfigDto(@NotNull @Min(1) @Max(3650) Integer maxRestrictionDays,
                            @NotNull @Min(1) @Max(3650) Integer maxBanDays) {}

    /** {@code moderator} is null when shown to the sanctioned user. */
    public record ActionDto(Long id, ModerationActionType type, UserSummary target, UserSummary moderator, Long postId,
                            String reason, Instant createdAt, Instant expiresAt, Instant revokedAt, AppealDto appeal) {
        public static ActionDto of(ModerationAction a, Appeal appeal, boolean forStaff) {
            return new ActionDto(a.getId(), a.getType(), UserSummary.of(a.getTargetUser()),
                    forStaff ? UserSummary.of(a.getModerator()) : null,
                    a.getPost() == null ? null : a.getPost().getId(), a.getReason(), a.getCreatedAt(),
                    a.getExpiresAt(), a.getRevokedAt(), appeal == null ? null : AppealDto.of(appeal));
        }
    }

    public record AppealDto(Long id, AppealStatus status, String message, String resolutionNote, Instant createdAt,
                            Instant resolvedAt) {
        public static AppealDto of(Appeal a) {
            return new AppealDto(a.getId(), a.getStatus(), a.getMessage(), a.getResolutionNote(), a.getCreatedAt(),
                    a.getResolvedAt());
        }
    }

    public record JobRun(String name, Instant finishedAt, boolean ok, String detail) {}

    public record HealthDto(boolean databaseUp, String postgisVersion, Map<String, String> integrations,
                            Map<String, Long> counts, List<JobRun> jobs) {}
}
