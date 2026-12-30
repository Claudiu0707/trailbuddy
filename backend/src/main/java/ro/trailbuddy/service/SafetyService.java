package ro.trailbuddy.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.trailbuddy.config.ApiException;
import ro.trailbuddy.config.AppProperties;
import ro.trailbuddy.dto.SafetyDtos.*;
import ro.trailbuddy.entity.*;
import ro.trailbuddy.repository.*;
import ro.trailbuddy.security.AuthUser;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class SafetyService {
    /** Someone may vote the same way again only after they could plausibly have been back on the trail. */
    static final Duration VOTE_COOLDOWN = Duration.ofHours(12);
    static final int NOT_SEEN_TO_RESOLVE = 3;
    static final double MIN_FRESHNESS = 0.05;
    private static final double LINK_RADIUS_M = 300;
    private static final double HAZARD_RADIUS_M = 500;
    private static final double WILDLIFE_RADIUS_M = 1000;

    private final HazardReportRepository hazards;
    private final AnimalActivityRepository animals;
    private final HazardVoteRepository votes;
    private final TrailRepository trails;
    private final UserService users;
    private final AppProperties properties;
    private final Clock clock;

    /** An optional circle; either all three parts are given or none. */
    public record Area(Double lat, Double lng, Double radiusKm) {
        public Area {
            int given = (lat == null ? 0 : 1) + (lng == null ? 0 : 1) + (radiusKm == null ? 0 : 1);
            if (given != 0 && given != 3) {
                throw ApiException.badRequest("INCOMPLETE_AREA", "lat, lng and radiusKm must be used together");
            }
        }

        boolean everywhere() {
            return lat == null;
        }
    }

    @Transactional(readOnly = true)
    public List<HazardDto> hazards(Area area, Long trailId) {
        List<TrailHazardReport> found = trailId != null ? hazards.findActiveNearTrail(trailId, HAZARD_RADIUS_M)
                : area.everywhere() ? hazards.findActive()
                : hazards.findActiveWithin(area.lat(), area.lng(), area.radiusKm() * 1000);
        return found.stream().map(HazardDto::of).toList();
    }

    public HazardDto reportHazard(AuthUser me, HazardRequest r) {
        TrailHazardReport h = new TrailHazardReport();
        h.setReporter(users.get(me.id()));
        h.setHazardType(r.type());
        h.setLocation(Geo.point(r.lat(), r.lng()));
        h.setTrail(trail(r.trailId(), r.lat(), r.lng()));
        h.setDescription(r.description());
        h.setPhotoUrl(r.photoUrl());
        h.setCreatedAt(clock.instant());
        h.setLastConfirmedAt(clock.instant());
        return HazardDto.of(hazards.save(h));
    }

    public HazardDto vote(AuthUser me, Long id, HazardVoteKind kind) {
        TrailHazardReport h = activeHazard(id);
        if (h.getReporter().getId().equals(me.id())) {
            throw ApiException.conflict("OWN_REPORT", "This is your own report. Resolve it once the hazard is gone.");
        }
        Instant now = clock.instant();
        HazardVote vote = votes.findByHazardIdAndUserIdAndKind(id, me.id(), kind).orElse(null);
        boolean first = vote == null;
        if (first) {
            vote = new HazardVote();
            vote.setHazardId(id);
            vote.setUserId(me.id());
            vote.setKind(kind);
        } else if (vote.getCreatedAt().isAfter(now.minus(VOTE_COOLDOWN))) {
            throw ApiException.conflict("ALREADY_VOTED", "You already did this recently");
        }
        vote.setCreatedAt(now);
        votes.save(vote);
        switch (kind) {
            case CONFIRM -> {
                // Coming back later refreshes the report, but one person only ever counts once.
                h.setConfirmationsCount(h.getConfirmationsCount() + (first ? 1 : 0));
                h.setNotSeenCount(0);
                h.setLastConfirmedAt(now);
                h.setFreshness(1);
            }
            case BUMP -> h.setBumpCount(h.getBumpCount() + 1);
            case NOT_SEEN -> {
                h.setNotSeenCount(h.getNotSeenCount() + 1);
                h.setFreshness(h.getFreshness() * 0.6);
                if (h.getNotSeenCount() >= NOT_SEEN_TO_RESOLVE) {
                    markResolved(h);
                }
            }
        }
        return HazardDto.of(h);
    }

    /** Closing a safety report is reserved for its author and moderators; others use "not seen". */
    public HazardDto resolve(AuthUser me, Long id) {
        TrailHazardReport h = activeHazard(id);
        requireReporterOrModerator(me, h.getReporter());
        markResolved(h);
        return HazardDto.of(h);
    }

    public void deleteHazard(AuthUser me, Long id) {
        TrailHazardReport h = hazards.findForUpdate(id).orElseThrow(() -> ApiException.notFound("Hazard report"));
        requireReporterOrModerator(me, h.getReporter());
        hazards.delete(h);
    }

    @Transactional(readOnly = true)
    public List<WildlifeDto> wildlife(Area area, Long trailId) {
        List<AnimalActivity> found = trailId != null ? animals.findActiveNearTrail(trailId, WILDLIFE_RADIUS_M)
                : area.everywhere() ? animals.findActive()
                : animals.findActiveWithin(area.lat(), area.lng(), area.radiusKm() * 1000);
        return found.stream().map(WildlifeDto::of).toList();
    }

    public WildlifeDto reportWildlife(AuthUser me, WildlifeRequest r) {
        AnimalActivity a = new AnimalActivity();
        a.setReporter(users.get(me.id()));
        a.setAnimalType(r.animal());
        a.setActivityLevel(r.activity());
        a.setLocation(Geo.point(r.lat(), r.lng()));
        a.setTrail(trail(r.trailId(), r.lat(), r.lng()));
        a.setDescription(r.description());
        a.setPhotoUrl(r.photoUrl());
        a.setCreatedAt(clock.instant());
        a.setLastConfirmedAt(clock.instant());
        return WildlifeDto.of(animals.save(a));
    }

    public WildlifeDto confirmWildlife(AuthUser me, Long id) {
        AnimalActivity a = animals.findForUpdate(id).orElseThrow(() -> ApiException.notFound("Wildlife report"));
        if (a.getReporter().getId().equals(me.id())) {
            throw ApiException.conflict("OWN_REPORT", "You cannot confirm your own report");
        }
        if (animals.addConfirmation(id, me.id()) == 0) {
            throw ApiException.conflict("ALREADY_VOTED", "You already confirmed this sighting");
        }
        a.setConfirmationsCount(a.getConfirmationsCount() + 1);
        a.setLastConfirmedAt(clock.instant());
        a.setFreshness(1);
        return WildlifeDto.of(a);
    }

    public void deleteWildlife(AuthUser me, Long id) {
        AnimalActivity a = animals.findForUpdate(id).orElseThrow(() -> ApiException.notFound("Wildlife report"));
        requireReporterOrModerator(me, a.getReporter());
        animals.delete(a);
    }

    /** Recomputes freshness and archives reports that are stale or were resolved a while ago. */
    public int decayAndArchive() {
        Instant now = clock.instant();
        hazards.decay(now);
        animals.decay(now);
        return hazards.archiveStale(now, MIN_FRESHNESS, now.minus(properties.jobs().resolvedReportRetention()))
                + animals.archiveStale(now, MIN_FRESHNESS);
    }

    private TrailHazardReport activeHazard(Long id) {
        TrailHazardReport h = hazards.findForUpdate(id).orElseThrow(() -> ApiException.notFound("Hazard report"));
        if (h.isResolved()) {
            throw ApiException.conflict("ALREADY_RESOLVED", "This hazard is already resolved");
        }
        return h;
    }

    private void markResolved(TrailHazardReport h) {
        h.setResolved(true);
        h.setResolvedAt(clock.instant());
    }

    private Trail trail(Long trailId, double lat, double lng) {
        if (trailId != null) {
            return trails.findByIdAndArchivedAtIsNull(trailId).orElseThrow(() -> ApiException.notFound("Trail"));
        }
        return trails.findNearestId(lat, lng, LINK_RADIUS_M).flatMap(trails::findById).orElse(null);
    }

    private static void requireReporterOrModerator(AuthUser me, User reporter) {
        if (!me.isModerator() && !reporter.getId().equals(me.id())) {
            throw ApiException.forbidden("Only the reporter or a moderator can do this");
        }
    }
}
