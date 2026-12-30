package ro.trailbuddy.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.prep.PreparedGeometry;
import org.locationtech.jts.geom.prep.PreparedGeometryFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import ro.trailbuddy.config.ApiException;
import ro.trailbuddy.dto.PageDto;
import ro.trailbuddy.dto.TrailDtos.*;
import ro.trailbuddy.entity.*;
import ro.trailbuddy.integration.IntegrationException;
import ro.trailbuddy.integration.OverpassClient;
import ro.trailbuddy.repository.*;
import ro.trailbuddy.repository.TrailSearchRepository.Filter;
import ro.trailbuddy.repository.TrailSearchRepository.Row;
import ro.trailbuddy.security.AuthUser;

import java.time.Clock;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class TrailService {
    private final TrailRepository trails;
    private final TrailSearchRepository search;
    private final TrailReviewRepository reviews;
    private final TrailCommentRepository comments;
    private final TrailMediaRepository media;
    private final RegionService regions;
    private final UserService users;
    private final StorageService storage;
    private final OverpassClient overpass;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public enum Sort { NAME, LENGTH, RATING, SAFETY }

    @Transactional(readOnly = true)
    public PageDto<TrailSummary> list(Filter filter, Sort sort, int page, int size) {
        record Scored(Row row, RiskDto risk) {}
        Comparator<Scored> order = switch (sort) {
            case NAME -> Comparator.comparing(s -> 0); // already sorted by name; the sort below is stable
            case LENGTH -> Comparator.comparingDouble(s -> s.row().lengthKm());
            case RATING -> Comparator.comparing((Scored s) -> s.row().averageRating(),
                    Comparator.nullsLast(Comparator.reverseOrder()));
            case SAFETY -> Comparator.comparingInt(s -> s.risk().score());
        };
        List<Scored> all = search.search(filter).stream()
                .map(r -> new Scored(r, RiskAssessor.assess(r))).sorted(order).toList();
        int from = (int) Math.min((long) page * size, all.size());
        int to = Math.min(from + size, all.size());
        List<Scored> slice = all.subList(from, to);
        Map<Long, List<double[]>> routes = search.simplifiedRoutes(slice.stream().map(s -> s.row().id()).toList());
        return new PageDto<>(slice.stream().map(s -> summary(s.row(), s.risk(), routes.get(s.row().id()))).toList(),
                page, size, all.size(), to < all.size());
    }

    @Transactional(readOnly = true)
    public TrailDetail detail(Long id) {
        Trail trail = get(id);
        Row row = search.findOne(id).orElseThrow(() -> ApiException.notFound("Trail"));
        List<double[]> route = Geo.latLngs(trail.getRouteLine().getCoordinates());
        return new TrailDetail(summary(row, RiskAssessor.assess(row), route), trail.getDescription(),
                trail.getWaypoints(), route, trail.getOsmId() != null);
    }

    public Long create(TrailRequest r) {
        LineString line = Geo.line(r.route());
        Trail trail = new Trail();
        trail.setRegion(regions.get(r.regionId()));
        trail.setName(r.name().trim());
        trail.setDescription(r.description());
        trail.setRouteLine(line);
        List<Waypoint> waypoints = r.waypoints() == null ? List.of() : r.waypoints().stream()
                .map(w -> new Waypoint(w.name(), w.lat(), w.lng(), w.elevationM())).toList();
        trail.setWaypoints(waypoints);
        trail.setDifficulty(r.difficulty());
        trail.setMarking(r.marking());
        trail.setStatus(r.status() == null ? TrailStatus.OPEN : r.status());
        trail.setLengthKm(r.lengthKm() != null ? r.lengthKm() : length(line));
        trail.setElevationGainM(r.elevationGainM());
        trail.setMaxAltitudeM(r.maxAltitudeM());
        return trails.save(trail).getId();
    }

    public void patch(Long id, TrailPatch p) {
        Trail trail = get(id);
        if (p.name() != null) {
            trail.setName(p.name().trim());
        }
        if (p.description() != null) {
            trail.setDescription(p.description());
        }
        if (p.difficulty() != null) {
            trail.setDifficulty(p.difficulty());
        }
        if (p.marking() != null) {
            trail.setMarking(p.marking());
        }
        if (p.status() != null) {
            trail.setStatus(p.status());
        }
    }

    public void archive(Long id) {
        get(id).setArchivedAt(clock.instant());
    }

    /**
     * Imports hiking relations crossing the region. Re-running updates the geometry of known relations but keeps
     * edits made in TrailBuddy (name, difficulty, status) and never brings back archived trails.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public OverpassSyncResult syncOverpass(OverpassSyncRequest request) {
        Region region = regions.get(request.regionId());
        List<OverpassClient.Route> routes;
        try {
            routes = overpass.hikingRoutes(region.getBoundary().getEnvelopeInternal());
        } catch (IntegrationException e) {
            log.warn("Overpass import failed for region {}", region.getId(), e);
            throw new ApiException(HttpStatus.BAD_GATEWAY, "OVERPASS_UNAVAILABLE",
                    "OpenStreetMap data could not be fetched. Please try again in a few minutes.");
        }
        PreparedGeometry boundary = PreparedGeometryFactory.prepare(region.getBoundary());
        return transaction.execute(tx -> {
            int imported = 0;
            int updated = 0;
            int skipped = 0;
            for (OverpassClient.Route route : routes) {
                Trail trail = trails.findByOsmId(route.osmId()).orElse(null);
                if (!boundary.intersects(route.line()) || (trail != null && trail.getArchivedAt() != null)) {
                    skipped++;
                    continue;
                }
                boolean isNew = trail == null;
                if (isNew) {
                    trail = new Trail();
                    trail.setOsmId(route.osmId());
                    trail.setRegion(region);
                    trail.setName(route.name());
                    trail.setDescription(route.description());
                    trail.setDifficulty(route.difficulty());
                    trail.setMarking(route.marking());
                    imported++;
                } else {
                    updated++;
                }
                if (isNew || !trail.getRouteLine().equalsExact(route.line(), 1e-5)) {
                    trail.setRouteLine(route.line());
                    trail.setLengthKm(length(route.line()));
                    trail.setElevationProfile(null);
                    trail.setElevationGainM(null);
                    trail.setMaxAltitudeM(null);
                }
                trails.save(trail);
            }
            return new OverpassSyncResult(imported, updated, skipped);
        });
    }

    @Transactional(readOnly = true)
    public PageDto<ReviewDto> reviews(Long id, int page, int size) {
        get(id);
        Page<TrailReview> found = reviews.findByTrailIdOrderByCreatedAtDescIdDesc(id, PageRequest.of(page, size));
        return PageDto.of(found, found.stream().map(ReviewDto::of).toList());
    }

    /** One review per person: posting again replaces it. */
    public ReviewDto review(AuthUser me, Long id, ReviewRequest request) {
        TrailReview review = reviews.findByTrailIdAndAuthorId(id, me.id()).orElseGet(TrailReview::new);
        review.setTrail(get(id));
        review.setAuthor(users.get(me.id()));
        review.setRating(request.rating());
        review.setBody(request.body());
        review.setCreatedAt(clock.instant());
        return ReviewDto.of(reviews.save(review));
    }

    @Transactional(readOnly = true)
    public PageDto<CommentDto> comments(Long id, int page, int size) {
        get(id);
        Page<TrailComment> found = comments.findByTrailIdOrderByCreatedAtDescIdDesc(id, PageRequest.of(page, size));
        return PageDto.of(found, found.stream().map(CommentDto::of).toList());
    }

    public CommentDto comment(AuthUser me, Long id, CommentRequest request) {
        TrailComment comment = new TrailComment();
        comment.setTrail(get(id));
        comment.setAuthor(users.get(me.id()));
        comment.setBody(request.body().trim());
        return CommentDto.of(comments.save(comment));
    }

    @Transactional(readOnly = true)
    public PageDto<MediaDto> media(Long id, int page, int size) {
        get(id);
        Page<TrailMedia> found = media.findByTrailIdOrderByCreatedAtDescIdDesc(id, PageRequest.of(page, size));
        return PageDto.of(found, found.stream().map(MediaDto::of).toList());
    }

    public MediaDto addMedia(AuthUser me, Long id, MultipartFile file, String caption) {
        TrailMedia item = new TrailMedia();
        item.setTrail(get(id));
        item.setAuthor(users.get(me.id()));
        item.setCaption(caption);
        item.setUrl(storage.storeImage(file));
        return MediaDto.of(media.save(item));
    }

    public void deleteReview(AuthUser me, Long trailId, Long id) {
        TrailReview r = reviews.findById(id).filter(x -> x.getTrail().getId().equals(trailId))
                .orElseThrow(() -> ApiException.notFound("Review"));
        requireAuthorOrModerator(me, r.getAuthor());
        reviews.delete(r);
    }

    public void deleteComment(AuthUser me, Long trailId, Long id) {
        TrailComment c = comments.findById(id).filter(x -> x.getTrail().getId().equals(trailId))
                .orElseThrow(() -> ApiException.notFound("Comment"));
        requireAuthorOrModerator(me, c.getAuthor());
        comments.delete(c);
    }

    public void deleteMedia(AuthUser me, Long trailId, Long id) {
        TrailMedia m = media.findById(id).filter(x -> x.getTrail().getId().equals(trailId))
                .orElseThrow(() -> ApiException.notFound("Photo"));
        requireAuthorOrModerator(me, m.getAuthor());
        media.delete(m);
    }

    Trail get(Long id) {
        return trails.findByIdAndArchivedAtIsNull(id).orElseThrow(() -> ApiException.notFound("Trail"));
    }

    static void requireAuthorOrModerator(AuthUser me, User author) {
        if (!me.isModerator() && !author.getId().equals(me.id())) {
            throw ApiException.forbidden("You can only delete your own content");
        }
    }

    private static double length(LineString line) {
        return Math.round(Geo.lengthKm(line.getCoordinates()) * 100) / 100.0;
    }

    private static TrailSummary summary(Row r, RiskDto risk, List<double[]> route) {
        return new TrailSummary(r.id(), r.regionId(), r.regionName(), r.name(), r.difficulty(), r.marking(), r.status(),
                r.lengthKm(), r.elevationGainM(), r.maxAltitudeM(), r.averageRating(), r.reviewCount(), r.coverUrl(),
                r.hazardCount(), r.wildlifeCount(), risk, route);
    }
}
