package ro.trailbuddy.service;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import ro.trailbuddy.config.AppProperties;
import ro.trailbuddy.dto.ModerationDtos.HealthDto;
import ro.trailbuddy.scheduler.MaintenanceJobs;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class HealthService {
    private final JdbcTemplate jdbc;
    private final AppProperties properties;
    private final MaintenanceJobs jobs;

    public HealthDto health() {
        AppProperties.Integrations i = properties.integrations();
        Map<String, String> integrations = new LinkedHashMap<>();
        integrations.put("Weather", i.weatherMode().name());
        integrations.put("Overpass", i.overpassMode().name());
        integrations.put("Elevation", i.elevationMode().name());
        integrations.put("Geocoding", i.geocodingMode().name());
        try {
            Map<String, Long> counts = new LinkedHashMap<>();
            counts.put("Users", count("SELECT count(*) FROM users"));
            counts.put("Trails", count("SELECT count(*) FROM trails WHERE archived_at IS NULL"));
            counts.put("Posts", count("SELECT count(*) FROM posts WHERE deleted_at IS NULL"));
            counts.put("Active hazards",
                    count("SELECT count(*) FROM trail_hazard_reports WHERE archived_at IS NULL AND NOT resolved"));
            counts.put("Upcoming adventures", count("SELECT count(*) FROM adventures WHERE status = 'UPCOMING'"));
            counts.put("Open appeals", count("SELECT count(*) FROM appeals WHERE status = 'PENDING'"));
            return new HealthDto(true, jdbc.queryForObject("SELECT postgis_lib_version()", String.class), integrations,
                    counts, jobs.lastRuns());
        } catch (DataAccessException e) {
            return new HealthDto(false, null, integrations, Map.of(), jobs.lastRuns());
        }
    }

    private Long count(String sql) {
        return jdbc.queryForObject(sql, Long.class);
    }
}
