package ro.trailbuddy.integration;

import org.locationtech.jts.geom.Coordinate;

import java.util.List;

/** Smooth, repeatable surface between roughly 800 and 2400 m; a placeholder shape, not terrain. */
public class MockElevationClient implements ElevationClient {
    @Override
    public List<Double> elevations(List<Coordinate> points) {
        return points.stream()
                .map(c -> (double) Math.round(1600 + 500 * Math.sin(c.y * 60) + 300 * Math.cos(c.x * 45))).toList();
    }

    @Override
    public boolean simulated() {
        return true;
    }
}
