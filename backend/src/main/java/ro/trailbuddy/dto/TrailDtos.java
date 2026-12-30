package ro.trailbuddy.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import ro.trailbuddy.dto.UserDtos.UserSummary;
import ro.trailbuddy.entity.*;

import java.time.Instant;
import java.util.List;

/** All coordinates are [latitude, longitude]. */
public final class TrailDtos {
    private TrailDtos() {}

    public record RegionDto(Long id, String name, String description, List<double[]> boundary) {}

    public record RegionRequest(@NotBlank @Size(max = 120) String name, @Size(max = 2000) String description,
                                @NotNull @Size(min = 3, max = 5000) List<double[]> boundary,
                                @Min(0) @Max(2600) Integer forecastElevationM) {}

    public enum RiskLevel { LOW, MODERATE, HIGH, EXTREME }

    public record RiskDto(RiskLevel level, int score, List<String> reasons) {}

    public record TrailSummary(Long id, Long regionId, String regionName, String name, Difficulty difficulty,
                               String marking, TrailStatus status, double lengthKm, Integer elevationGainM,
                               Integer maxAltitudeM, Double averageRating, int reviewCount, String coverUrl,
                               int hazardCount, int wildlifeCount, RiskDto risk, List<double[]> route) {}

    public record TrailDetail(TrailSummary summary, String description, List<Waypoint> waypoints,
                              List<double[]> route, boolean fromOpenStreetMap) {}

    public record WaypointRequest(@NotBlank @Size(max = 120) String name, @Min(-90) @Max(90) double lat,
                                  @Min(-180) @Max(180) double lng, @Min(0) @Max(9000) Double elevationM) {}

    /** Missing length, gain and altitude are worked out from the route where possible. */
    public record TrailRequest(@NotNull Long regionId, @NotBlank @Size(max = 200) String name,
                               @Size(max = 4000) String description,
                               @NotNull @Size(min = 2, max = 20000) List<double[]> route,
                               @Size(max = 200) List<@Valid @NotNull WaypointRequest> waypoints,
                               @NotNull Difficulty difficulty, @Size(max = 60) String marking, TrailStatus status,
                               @Positive @Max(2000) Double lengthKm, @Min(0) @Max(20000) Integer elevationGainM,
                               @Min(0) @Max(9000) Integer maxAltitudeM) {}

    public record TrailPatch(@Size(min = 1, max = 200) String name, @Size(max = 4000) String description,
                             Difficulty difficulty, @Size(max = 60) String marking, TrailStatus status) {}

    public record OverpassSyncRequest(@NotNull Long regionId) {}

    public record OverpassSyncResult(int imported, int updated, int skipped) {}

    public enum ElevationSource { MEASURED, WAYPOINTS, SIMULATED }

    public record ElevationMarker(String kind, String label, double distanceKm, Long reportId) {}

    public record ElevationDto(ElevationSource source, List<ElevationPoint> points, List<ElevationMarker> markers) {}

    public record ReviewRequest(@Min(1) @Max(5) int rating, @Size(max = 2000) String body) {}

    public record ReviewDto(Long id, UserSummary author, int rating, String body, Instant createdAt) {
        public static ReviewDto of(TrailReview r) {
            return new ReviewDto(r.getId(), UserSummary.of(r.getAuthor()), r.getRating(), r.getBody(), r.getCreatedAt());
        }
    }

    public record CommentRequest(@NotBlank @Size(max = 2000) String body) {}

    public record CommentDto(Long id, UserSummary author, String body, Instant createdAt) {
        public static CommentDto of(TrailComment c) {
            return new CommentDto(c.getId(), UserSummary.of(c.getAuthor()), c.getBody(), c.getCreatedAt());
        }
    }

    public record MediaDto(Long id, UserSummary author, String url, String caption, Instant createdAt) {
        public static MediaDto of(TrailMedia m) {
            return new MediaDto(m.getId(), UserSummary.of(m.getAuthor()), m.getUrl(), m.getCaption(), m.getCreatedAt());
        }
    }

    public record WeatherDto(Long regionId, String regionName, double temperature, double windSpeed, int precipProb,
                             String conditionSummary, WarningLevel warningLevel, String warningMessage,
                             List<DailyForecast> forecast, boolean simulated, boolean stale, Instant lastUpdated) {}

    public record PlaceDto(String kind, String name, double lat, double lng, Long trailId) {}

    public record UploadDto(String url) {}
}
