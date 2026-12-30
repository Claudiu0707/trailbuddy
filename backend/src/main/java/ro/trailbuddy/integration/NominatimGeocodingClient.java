package ro.trailbuddy.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class NominatimGeocodingClient implements GeocodingClient {
    private final RestClient http;
    private final String url;
    private long lastRequest;

    public NominatimGeocodingClient(RestClient http, String url) {
        this.http = http;
        this.url = url;
    }

    /** Synchronized and spaced out: the public server allows one request per second. */
    @Override
    public synchronized List<Place> search(String query) {
        try {
            long wait = lastRequest + 1000 - System.currentTimeMillis();
            if (wait > 0) {
                Thread.sleep(wait);
            }
            lastRequest = System.currentTimeMillis();
            JsonNode body = http.get().uri(UriComponentsBuilder.fromUriString(url)
                    .queryParam("q", "{q}").queryParam("format", "jsonv2").queryParam("countrycodes", "ro")
                    .queryParam("limit", 5).encode().buildAndExpand(Map.of("q", query)).toUri())
                    .retrieve().body(JsonNode.class);
            List<Place> places = new ArrayList<>();
            body.forEach(p -> places.add(new Place(p.required("display_name").asText(),
                    p.required("lat").asDouble(), p.required("lon").asDouble())));
            return places;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return List.of();
        } catch (RuntimeException e) {
            throw new IntegrationException("Geocoding service unavailable", e);
        }
    }
}
