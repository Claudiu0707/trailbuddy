package ro.trailbuddy.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.trailbuddy.entity.*;
import ro.trailbuddy.repository.AdventureParticipationRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

/** Tells people with a trip coming up in a region when its weather warning gets serious. */
@Service
@RequiredArgsConstructor
@Transactional
public class WeatherAlertService {
    private static final Duration HORIZON = Duration.ofDays(3);

    private final AdventureParticipationRepository participations;
    private final NotificationService notifications;
    private final Clock clock;

    public void warnParticipants(Region region, RegionWeatherStatus status) {
        Instant now = clock.instant();
        String level = status.getWarningLevel().name().toLowerCase(Locale.ROOT);
        for (AdventureParticipation p : participations.findAcceptedInRegion(region.getId(), now, now.plus(HORIZON))) {
            notifications.notify(p.getUser(), NotificationType.WEATHER_WARNING, null,
                    "Weather warning (%s) in %s for \"%s\". %s".formatted(level, region.getName(),
                            p.getAdventure().getTitle(), status.getWarningMessage()),
                    "ADVENTURE", p.getAdventure().getId());
        }
    }
}
