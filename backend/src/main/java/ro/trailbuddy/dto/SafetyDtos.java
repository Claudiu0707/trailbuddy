package ro.trailbuddy.dto;

import jakarta.validation.constraints.*;
import ro.trailbuddy.dto.UserDtos.UserSummary;
import ro.trailbuddy.entity.*;

import java.time.Instant;

public final class SafetyDtos {
    private SafetyDtos() {}

    public record HazardRequest(@NotNull HazardType type, @NotNull @Min(-90) @Max(90) Double lat,
                                @NotNull @Min(-180) @Max(180) Double lng, Long trailId,
                                @Size(max = 1000) String description,
                                @Pattern(regexp = UserDtos.UPLOAD_PATTERN, message = "must be an uploaded image")
                                String photoUrl) {}

    public record HazardDto(Long id, HazardType type, double lat, double lng, Long trailId, String trailName,
                            String description, String photoUrl, UserSummary reporter, int confirmationsCount,
                            int bumpCount, int notSeenCount, boolean resolved, Instant resolvedAt,
                            Instant lastConfirmedAt, double freshness, Instant createdAt) {
        public static HazardDto of(TrailHazardReport h) {
            Trail t = h.getTrail();
            return new HazardDto(h.getId(), h.getHazardType(), h.getLocation().getY(), h.getLocation().getX(),
                    t == null ? null : t.getId(), t == null ? null : t.getName(), h.getDescription(), h.getPhotoUrl(),
                    UserSummary.of(h.getReporter()), h.getConfirmationsCount(), h.getBumpCount(), h.getNotSeenCount(),
                    h.isResolved(), h.getResolvedAt(), h.getLastConfirmedAt(), h.getFreshness(), h.getCreatedAt());
        }
    }

    public record WildlifeRequest(@NotNull AnimalType animal, @NotNull ActivityLevel activity,
                                  @NotNull @Min(-90) @Max(90) Double lat, @NotNull @Min(-180) @Max(180) Double lng,
                                  Long trailId, @Size(max = 1000) String description,
                                  @Pattern(regexp = UserDtos.UPLOAD_PATTERN, message = "must be an uploaded image")
                                  String photoUrl) {}

    public record WildlifeDto(Long id, AnimalType animal, ActivityLevel activity, double lat, double lng, Long trailId,
                              String trailName, String description, String photoUrl, UserSummary reporter,
                              int confirmationsCount, Instant lastConfirmedAt, double freshness, Instant createdAt) {
        public static WildlifeDto of(AnimalActivity a) {
            Trail t = a.getTrail();
            return new WildlifeDto(a.getId(), a.getAnimalType(), a.getActivityLevel(), a.getLocation().getY(),
                    a.getLocation().getX(), t == null ? null : t.getId(), t == null ? null : t.getName(),
                    a.getDescription(), a.getPhotoUrl(), UserSummary.of(a.getReporter()), a.getConfirmationsCount(),
                    a.getLastConfirmedAt(), a.getFreshness(), a.getCreatedAt());
        }
    }
}
