package ro.trailbuddy.integration;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.locationtech.jts.geom.Coordinate;
import ro.trailbuddy.entity.Difficulty;
import ro.trailbuddy.integration.OverpassClient.Route;
import ro.trailbuddy.service.Geo;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Turns `out geom` relations into single lines by joining their member ways end to end. */
@Slf4j
public final class OverpassParser {
    /** Ways further apart than this are separate pieces, not a mapping gap. */
    private static final double MAX_GAP_KM = 0.15;

    private OverpassParser() {}

    /**
     * Reads element by element, because busy Overpass servers sometimes cut the response
     * short or drop the connection. Routes received in full are kept; the next sync picks up the rest.
     */
    public static List<Route> parse(ObjectMapper mapper, InputStream in) throws IOException {
        List<Route> routes = new ArrayList<>();
        try (JsonParser parser = mapper.getFactory().createParser(in)) {
            while (parser.nextToken() != null) {
                if (parser.currentToken() == JsonToken.START_ARRAY && "elements".equals(parser.currentName())) {
                    while (parser.nextToken() == JsonToken.START_OBJECT) {
                        Route route = route(mapper.readTree(parser));
                        if (route != null) {
                            routes.add(route);
                        }
                    }
                }
            }
        } catch (IOException e) {
            if (routes.isEmpty()) {
                throw e;
            }
            log.warn("Overpass response was cut short; keeping the {} complete routes", routes.size());
        }
        return routes;
    }

    private static Route route(JsonNode element) {
        JsonNode tags = element.path("tags");
        String name = tags.path("name").asText("").trim();
        if (!"relation".equals(element.path("type").asText()) || name.isEmpty()) {
            return null;
        }
        List<List<Coordinate>> ways = new ArrayList<>();
        for (JsonNode member : element.path("members")) {
            if ("way".equals(member.path("type").asText()) && member.path("geometry").size() > 1) {
                List<Coordinate> way = new ArrayList<>();
                member.get("geometry").forEach(p -> {
                    if (p.hasNonNull("lat") && p.hasNonNull("lon")) {
                        way.add(new Coordinate(p.get("lon").asDouble(), p.get("lat").asDouble()));
                    }
                });
                if (way.size() > 1) {
                    ways.add(way);
                }
            }
        }
        List<Coordinate> line = longestLine(ways);
        if (line.size() < 2 || Geo.lengthKm(line.toArray(Coordinate[]::new)) == 0) {
            return null;
        }
        return new Route(element.path("id").asLong(), truncate(name, 200),
                truncate(tags.path("description").asText(null), 4000), marking(tags.path("osmc:symbol").asText("")),
                difficulty(tags.path("sac_scale").asText("")),
                Geo.FACTORY.createLineString(line.toArray(Coordinate[]::new)));
    }

    /** Greedily attaches the nearest remaining way to either end; when nothing is close, starts a new piece. */
    static List<Coordinate> longestLine(List<List<Coordinate>> ways) {
        List<List<Coordinate>> remaining = new ArrayList<>(ways);
        List<Coordinate> best = List.of();
        double bestLength = -1;
        while (!remaining.isEmpty()) {
            List<Coordinate> line = new ArrayList<>(remaining.removeFirst());
            while (attachNearest(line, remaining)) {
                // keep extending
            }
            double length = Geo.lengthKm(line.toArray(Coordinate[]::new));
            if (length > bestLength) {
                best = line;
                bestLength = length;
            }
        }
        return best;
    }

    private static boolean attachNearest(List<Coordinate> line, List<List<Coordinate>> remaining) {
        double nearest = MAX_GAP_KM;
        int index = -1;
        boolean atEnd = false;
        boolean reverse = false;
        for (int i = 0; i < remaining.size(); i++) {
            Coordinate first = remaining.get(i).getFirst();
            Coordinate last = remaining.get(i).getLast();
            double[] gaps = {Geo.distanceKm(line.getLast(), first), Geo.distanceKm(line.getLast(), last),
                    Geo.distanceKm(line.getFirst(), last), Geo.distanceKm(line.getFirst(), first)};
            for (int g = 0; g < 4; g++) {
                if (gaps[g] < nearest) {
                    nearest = gaps[g];
                    index = i;
                    atEnd = g < 2;
                    reverse = g % 2 == 1;
                }
            }
        }
        if (index < 0) {
            return false;
        }
        List<Coordinate> way = remaining.remove(index);
        if (reverse) {
            way = way.reversed();
        }
        line.addAll(atEnd ? line.size() : 0, way);
        return true;
    }

    static Difficulty difficulty(String sacScale) {
        return switch (sacScale) {
            case "hiking" -> Difficulty.EASY;
            case "demanding_mountain_hiking" -> Difficulty.HARD;
            case "alpine_hiking", "demanding_alpine_hiking", "difficult_alpine_hiking" -> Difficulty.EXPERT;
            default -> Difficulty.MEDIUM;
        };
    }

    /** osmc:symbol "red:white:red_stripe" becomes "red stripe". */
    static String marking(String symbol) {
        String[] parts = symbol.split(":");
        return parts.length < 3 || parts[2].isBlank() ? null : truncate(parts[2].replace('_', ' '), 60);
    }

    private static String truncate(String text, int max) {
        return text == null || text.length() <= max ? text : text.substring(0, max);
    }
}
