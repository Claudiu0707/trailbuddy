package ro.trailbuddy.integration;

import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.LineString;
import ro.trailbuddy.entity.Difficulty;

import java.util.List;

public interface OverpassClient {
    /** Named hiking routes that touch the bounding box (x = longitude, y = latitude). */
    List<Route> hikingRoutes(Envelope bounds);

    record Route(long osmId, String name, String description, String marking, Difficulty difficulty, LineString line) {}
}
