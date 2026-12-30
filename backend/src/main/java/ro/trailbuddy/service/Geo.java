package ro.trailbuddy.service;

import org.locationtech.jts.geom.*;
import ro.trailbuddy.config.ApiException;

import java.util.ArrayList;
import java.util.List;

/**
 * WGS84 helpers. The API speaks [lat, lng] pairs (Leaflet order); JTS and PostGIS use x=lng, y=lat.
 */
public final class Geo {
    public static final GeometryFactory FACTORY = new GeometryFactory(new PrecisionModel(), 4326);
    private static final double EARTH_DIAMETER_KM = 12742;

    private Geo() {}

    public static Point point(double lat, double lng) {
        return FACTORY.createPoint(new Coordinate(lng, lat));
    }

    public static LineString line(List<double[]> latLngs) {
        LineString line = FACTORY.createLineString(coordinates(latLngs));
        if (line.getLength() == 0) {
            throw ApiException.badRequest("INVALID_GEOMETRY", "The route must contain two different points");
        }
        return line;
    }

    public static Polygon polygon(List<double[]> latLngs) {
        List<double[]> ring = new ArrayList<>(latLngs);
        double[] first = ring.getFirst();
        double[] last = ring.getLast();
        if (first[0] != last[0] || first[1] != last[1]) {
            ring.add(first);
        }
        if (ring.size() < 4) {
            throw ApiException.badRequest("INVALID_GEOMETRY", "The boundary needs at least three points");
        }
        Polygon polygon = FACTORY.createPolygon(coordinates(ring));
        if (!polygon.isValid() || polygon.getArea() == 0) {
            throw ApiException.badRequest("INVALID_GEOMETRY", "The boundary must not cross itself");
        }
        return polygon;
    }

    public static List<double[]> latLngs(Coordinate[] coordinates) {
        List<double[]> out = new ArrayList<>(coordinates.length);
        for (Coordinate c : coordinates) {
            out.add(new double[]{c.y, c.x});
        }
        return out;
    }

    public static double distanceKm(Coordinate a, Coordinate b) {
        double dLat = Math.toRadians(b.y - a.y) / 2;
        double dLng = Math.toRadians(b.x - a.x) / 2;
        double h = Math.pow(Math.sin(dLat), 2)
                + Math.cos(Math.toRadians(a.y)) * Math.cos(Math.toRadians(b.y)) * Math.pow(Math.sin(dLng), 2);
        return EARTH_DIAMETER_KM * Math.asin(Math.min(1, Math.sqrt(h)));
    }

    public static double lengthKm(Coordinate[] line) {
        double total = 0;
        for (int i = 1; i < line.length; i++) {
            total += distanceKm(line[i - 1], line[i]);
        }
        return total;
    }

    /** Points spread evenly along the line, both ends included. */
    public static List<Coordinate> sample(Coordinate[] line, int count) {
        double total = lengthKm(line);
        List<Coordinate> out = new ArrayList<>(count);
        int segment = 1;
        double before = 0;
        double length = distanceKm(line[0], line[1]);
        for (int k = 0; k < count; k++) {
            double target = total * k / (count - 1);
            while (segment < line.length - 1 && before + length < target) {
                before += length;
                segment++;
                length = distanceKm(line[segment - 1], line[segment]);
            }
            double f = length == 0 ? 0 : Math.min(1, (target - before) / length);
            Coordinate a = line[segment - 1];
            Coordinate b = line[segment];
            out.add(new Coordinate(a.x + f * (b.x - a.x), a.y + f * (b.y - a.y)));
        }
        return out;
    }

    /** Position (0..1) along the line of the point on it closest to {@code target}. */
    public static double fractionAlong(Coordinate[] line, Coordinate target) {
        double total = lengthKm(line);
        double best = Double.MAX_VALUE;
        double bestAt = 0;
        double before = 0;
        // Local flat projection: good to well under a metre at trail scale.
        double kx = Math.cos(Math.toRadians(target.y));
        for (int i = 1; i < line.length; i++) {
            Coordinate a = line[i - 1];
            Coordinate b = line[i];
            double dx = (b.x - a.x) * kx;
            double dy = b.y - a.y;
            double norm = dx * dx + dy * dy;
            double f = norm == 0 ? 0
                    : Math.clamp(((target.x - a.x) * kx * dx + (target.y - a.y) * dy) / norm, 0, 1);
            double distance = distanceKm(new Coordinate(a.x + f * (b.x - a.x), a.y + f * (b.y - a.y)), target);
            double length = distanceKm(a, b);
            if (distance < best) {
                best = distance;
                bestAt = before + f * length;
            }
            before += length;
        }
        return total == 0 ? 0 : bestAt / total;
    }

    private static Coordinate[] coordinates(List<double[]> latLngs) {
        return latLngs.stream().map(p -> {
            if (p == null || p.length != 2 || !(Math.abs(p[0]) <= 90) || !(Math.abs(p[1]) <= 180)) {
                throw ApiException.badRequest("INVALID_GEOMETRY", "Coordinates must be [latitude, longitude] pairs");
            }
            return new Coordinate(p[1], p[0]);
        }).toArray(Coordinate[]::new);
    }
}
