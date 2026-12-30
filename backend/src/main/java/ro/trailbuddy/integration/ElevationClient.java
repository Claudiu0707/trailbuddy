package ro.trailbuddy.integration;

import org.locationtech.jts.geom.Coordinate;

import java.util.List;

public interface ElevationClient {
    /** Terrain height in metres for each coordinate, in order. */
    List<Double> elevations(List<Coordinate> points);

    /** True when the heights are generated rather than measured. */
    boolean simulated();
}
