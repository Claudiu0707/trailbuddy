package ro.trailbuddy.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.locationtech.jts.geom.Coordinate;
import org.springframework.stereotype.Service;
import ro.trailbuddy.config.ApiException;
import ro.trailbuddy.dto.TrailDtos.*;
import ro.trailbuddy.entity.ElevationPoint;
import ro.trailbuddy.entity.Trail;
import ro.trailbuddy.entity.Waypoint;
import ro.trailbuddy.integration.ElevationClient;
import ro.trailbuddy.integration.IntegrationException;
import ro.trailbuddy.integration.MockElevationClient;
import ro.trailbuddy.repository.HazardReportRepository;
import ro.trailbuddy.repository.TrailRepository;

import java.util.*;

/** Elevation profiles: stored measurements, then the terrain service, then waypoint heights, then a placeholder. */
@Service
@RequiredArgsConstructor
@Slf4j
public class ElevationService {
    private static final int SAMPLES = 60;
    private static final double GAIN_THRESHOLD_M = 10;

    private final TrailRepository trails;
    private final HazardReportRepository hazards;
    private final ElevationClient client;

    public ElevationDto profile(Long trailId) {
        Trail trail = trails.findByIdAndArchivedAtIsNull(trailId).orElseThrow(() -> ApiException.notFound("Trail"));
        ElevationSource source = ElevationSource.MEASURED;
        List<ElevationPoint> points = trail.getElevationProfile();
        if (points == null || points.isEmpty()) {
            points = client.simulated() ? null : measure(trail);
            if (points != null) {
                trails.save(trail);
            } else {
                points = fromWaypoints(trail);
                source = ElevationSource.WAYPOINTS;
                if (points.size() < 2) {
                    points = sample(trail, new MockElevationClient());
                    source = ElevationSource.SIMULATED;
                }
            }
        }
        return new ElevationDto(source, points, markers(trail));
    }

    /** Fills in the profile, gain and highest point from the terrain service. */
    private List<ElevationPoint> measure(Trail trail) {
        try {
            List<ElevationPoint> points = sample(trail, client);
            trail.setElevationProfile(points);
            if (trail.getElevationGainM() == null) {
                trail.setElevationGainM(gain(points));
            }
            if (trail.getMaxAltitudeM() == null) {
                trail.setMaxAltitudeM((int) Math.round(
                        points.stream().mapToDouble(ElevationPoint::elevationM).max().orElseThrow()));
            }
            return points;
        } catch (IntegrationException e) {
            log.warn("Elevation lookup failed for trail {}: {}", trail.getId(), e.getCause().toString());
            return null;
        }
    }

    private static List<ElevationPoint> sample(Trail trail, ElevationClient source) {
        List<Coordinate> samples = Geo.sample(trail.getRouteLine().getCoordinates(), SAMPLES);
        List<Double> heights = source.elevations(samples);
        List<ElevationPoint> points = new ArrayList<>(SAMPLES);
        for (int i = 0; i < SAMPLES; i++) {
            points.add(new ElevationPoint(round(trail.getLengthKm() * i / (SAMPLES - 1)), heights.get(i)));
        }
        return points;
    }

    private static List<ElevationPoint> fromWaypoints(Trail trail) {
        Coordinate[] line = trail.getRouteLine().getCoordinates();
        return trail.getWaypoints().stream().filter(w -> w.elevationM() != null)
                .map(w -> new ElevationPoint(distance(trail, line, w.lat(), w.lng()), w.elevationM()))
                .sorted(Comparator.comparingDouble(ElevationPoint::distanceKm)).toList();
    }

    private List<ElevationMarker> markers(Trail trail) {
        Coordinate[] line = trail.getRouteLine().getCoordinates();
        List<ElevationMarker> markers = new ArrayList<>();
        for (Waypoint w : trail.getWaypoints()) {
            markers.add(new ElevationMarker("WAYPOINT", w.name(), distance(trail, line, w.lat(), w.lng()), null));
        }
        hazards.findActiveNearTrail(trail.getId(), 500).forEach(h -> markers.add(
                new ElevationMarker("HAZARD", h.getHazardType().name(),
                        distance(trail, line, h.getLocation().getY(), h.getLocation().getX()), h.getId())));
        markers.sort(Comparator.comparingDouble(ElevationMarker::distanceKm));
        return markers;
    }

    /** Total climb, ignoring wiggles smaller than the accuracy of the terrain model. */
    static int gain(List<ElevationPoint> points) {
        double total = 0;
        double reference = points.getFirst().elevationM();
        for (ElevationPoint p : points) {
            double change = p.elevationM() - reference;
            if (Math.abs(change) >= GAIN_THRESHOLD_M) {
                total += Math.max(0, change);
                reference = p.elevationM();
            }
        }
        return (int) Math.round(total);
    }

    private static double distance(Trail trail, Coordinate[] line, double lat, double lng) {
        return round(trail.getLengthKm() * Geo.fractionAlong(line, new Coordinate(lng, lat)));
    }

    private static double round(double km) {
        return Math.round(km * 100) / 100.0;
    }
}
