package ro.trailbuddy.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.locationtech.jts.geom.Point;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import ro.trailbuddy.dto.TrailDtos.WeatherDto;
import ro.trailbuddy.entity.*;
import ro.trailbuddy.integration.IntegrationException;
import ro.trailbuddy.integration.MockWeatherClient;
import ro.trailbuddy.integration.WeatherClient;
import ro.trailbuddy.repository.RegionWeatherStatusRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Caches one forecast per region. When the provider is down the last real forecast is kept and marked stale;
 * generated numbers are only used when there is nothing real to show, and are always flagged as simulated.
 * Provider calls run outside any transaction so that a slow service does not hold a database connection.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WeatherService {
    static final Duration FRESH_FOR = Duration.ofHours(1);
    static final Duration MIN_REFRESH_INTERVAL = Duration.ofMinutes(10);
    private static final DateTimeFormatter MESSAGE_DATE = DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH);
    private static final Duration STALE_AFTER = Duration.ofHours(3);

    private final RegionService regions;
    private final RegionWeatherStatusRepository statuses;
    private final WeatherClient client;
    private final WeatherAlertService alerts;
    private final TransactionTemplate transaction;
    private final Clock clock;
    private final Map<Long, Instant> lastAttempt = new ConcurrentHashMap<>();

    public WeatherDto get(Long regionId) {
        return load(regionId, FRESH_FOR);
    }

    /** User-triggered refresh, rate limited per region. */
    public WeatherDto refresh(Long regionId) {
        return load(regionId, MIN_REFRESH_INTERVAL);
    }

    private WeatherDto load(Long regionId, Duration maxAge) {
        Region region = regions.get(regionId);
        Instant now = clock.instant();
        RegionWeatherStatus status = statuses.findById(regionId).orElse(null);
        boolean recentlyTried = lastAttempt.getOrDefault(regionId, Instant.MIN).isAfter(now.minus(MIN_REFRESH_INTERVAL));
        if (status == null || (status.getLastUpdated().isBefore(now.minus(maxAge)) && !recentlyTried)) {
            lastAttempt.put(regionId, now);
            status = fetchAndStore(region, status);
        }
        return dto(region, status, now);
    }

    private RegionWeatherStatus fetchAndStore(Region region, RegionWeatherStatus previous) {
        Point center = region.getBoundary().getInteriorPoint();
        WeatherClient.Report report;
        try {
            report = client.fetch(center.getY(), center.getX(), region.getForecastElevationM());
        } catch (IntegrationException e) {
            log.warn("Weather refresh failed for region {}: {}", region.getId(), e.getCause().toString());
            if (previous != null && !previous.isSimulated()) {
                return previous;
            }
            report = new MockWeatherClient(clock).fetch(center.getY(), center.getX(), region.getForecastElevationM());
        }
        RegionWeatherStatus status = toStatus(region, report);
        WarningLevel before = previous == null ? WarningLevel.NONE : previous.getWarningLevel();
        return transaction.execute(tx -> {
            RegionWeatherStatus saved = statuses.save(status);
            if (!saved.isSimulated() && saved.getWarningLevel().compareTo(before) > 0
                    && saved.getWarningLevel().compareTo(WarningLevel.ORANGE) >= 0) {
                alerts.warnParticipants(region, saved);
            }
            return saved;
        });
    }

    private RegionWeatherStatus toStatus(Region region, WeatherClient.Report report) {
        RegionWeatherStatus s = new RegionWeatherStatus();
        s.setRegionId(region.getId());
        s.setTemperature(report.temperature());
        s.setWindSpeed(report.windSpeedKmh());
        s.setPrecipProb(report.precipProb());
        s.setConditionSummary(report.summary());
        s.setForecast(report.days());
        s.setSimulated(report.simulated());
        s.setLastUpdated(clock.instant());
        // The headline warning covers today and tomorrow, the window for a go / no-go decision.
        List<DailyForecast> window = report.days().stream().limit(2).toList();
        DailyForecast worst = window.stream().max(Comparator.comparing(DailyForecast::warningLevel)).orElse(null);
        s.setWarningLevel(worst == null ? WarningLevel.NONE : worst.warningLevel());
        if (s.getWarningLevel() != WarningLevel.NONE) {
            s.setWarningMessage("%s on %s: gusts up to %.0f km/h, minimum %.0f °C, %d%% chance of precipitation."
                    .formatted(worst.summary(), worst.date().format(MESSAGE_DATE), worst.maxWindKmh(), worst.minTemp(), worst.precipProb()));
        }
        return s;
    }

    private static WeatherDto dto(Region region, RegionWeatherStatus s, Instant now) {
        return new WeatherDto(region.getId(), region.getName(), s.getTemperature(), s.getWindSpeed(),
                s.getPrecipProb(), s.getConditionSummary(), s.getWarningLevel(), s.getWarningMessage(),
                s.getForecast(), s.isSimulated(), s.getLastUpdated().isBefore(now.minus(STALE_AFTER)),
                s.getLastUpdated());
    }
}
