package ro.trailbuddy.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.locationtech.jts.geom.Coordinate;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class OpenMeteoElevationClient implements ElevationClient {
    /** Limit per request imposed by the service. */
    private static final int BATCH = 100;
    private final RestClient http;
    private final String url;

    public OpenMeteoElevationClient(RestClient http, String url) {
        this.http = http;
        this.url = url;
    }

    @Override
    public List<Double> elevations(List<Coordinate> points) {
        List<Double> out = new ArrayList<>(points.size());
        try {
            for (int i = 0; i < points.size(); i += BATCH) {
                List<Coordinate> batch = points.subList(i, Math.min(points.size(), i + BATCH));
                String lats = batch.stream().map(c -> format(c.y)).collect(Collectors.joining(","));
                String lngs = batch.stream().map(c -> format(c.x)).collect(Collectors.joining(","));
                JsonNode body = http.get().uri(UriComponentsBuilder.fromUriString(url)
                        .queryParam("latitude", lats).queryParam("longitude", lngs).build().toUri())
                        .retrieve().body(JsonNode.class);
                JsonNode values = body.required("elevation");
                if (values.size() != batch.size()) {
                    throw new IllegalArgumentException("Unexpected number of elevations");
                }
                values.forEach(v -> out.add(v.asDouble()));
            }
            return out;
        } catch (RuntimeException e) {
            throw new IntegrationException("Elevation service unavailable", e);
        }
    }

    @Override
    public boolean simulated() {
        return false;
    }

    private static String format(double degrees) {
        return String.format(Locale.ROOT, "%.5f", degrees);
    }
}
