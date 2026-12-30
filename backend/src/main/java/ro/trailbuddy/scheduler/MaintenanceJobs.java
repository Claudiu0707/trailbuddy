package ro.trailbuddy.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import ro.trailbuddy.config.AppProperties;
import ro.trailbuddy.dto.ModerationDtos.JobRun;
import ro.trailbuddy.repository.*;
import ro.trailbuddy.service.*;

import java.time.Clock;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.function.Supplier;

/** Periodic housekeeping. Every job is idempotent, so running it on several instances is harmless. */
@Component
@RequiredArgsConstructor
@Slf4j
public class MaintenanceJobs {
    private final SanctionService sanctions;
    private final AdventureService adventures;
    private final SafetyService safety;
    private final WeatherService weather;
    private final PostRepository posts;
    private final RevokedTokenRepository tokens;
    private final RegionRepository regions;
    private final TransactionTemplate transaction;
    private final AppProperties properties;
    private final Clock clock;
    private final Map<String, JobRun> lastRuns = new ConcurrentSkipListMap<>();

    public List<JobRun> lastRuns() {
        return List.copyOf(lastRuns.values());
    }

    @Scheduled(initialDelay = 10_000, fixedDelay = 5 * 60_000)
    public void liftExpiredSanctions() {
        run("Lift expired sanctions", () -> sanctions.liftExpired() + " lifted");
    }

    @Scheduled(initialDelay = 15_000, fixedDelay = 15 * 60_000)
    public void archivePastAdventures() {
        run("Archive past adventures", () -> adventures.archivePast() + " archived");
    }

    @Scheduled(initialDelay = 20_000, fixedDelay = 15 * 60_000)
    public void decaySafetyReports() {
        run("Decay safety reports", () -> safety.decayAndArchive() + " archived");
    }

    @Scheduled(initialDelay = 30_000, fixedDelay = 24 * 60 * 60_000)
    public void purge() {
        run("Purge deleted posts", () -> transaction.execute(tx ->
                posts.purgeDeletedBefore(clock.instant().minus(properties.jobs().postRetention())) + " posts, "
                        + tokens.deleteExpired(clock.instant()) + " expired tokens"));
    }

    @Scheduled(initialDelay = 40_000, fixedDelay = 15 * 60_000)
    public void refreshWeather() {
        run("Refresh weather", () -> {
            List<Long> due = regions.findIdsWithWeatherOlderThan(clock.instant().minus(Duration.ofHours(1)));
            due.forEach(weather::get);
            return due.size() + " regions";
        });
    }

    /** A failing job is logged and shown on the health page; it must not stop its own schedule. */
    private void run(String name, Supplier<String> job) {
        try {
            lastRuns.put(name, new JobRun(name, clock.instant(), true, job.get()));
        } catch (RuntimeException e) {
            log.error("Job failed: {}", name, e);
            lastRuns.put(name, new JobRun(name, clock.instant(), false, e.getClass().getSimpleName()));
        }
    }
}
