package ro.trailbuddy.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.locationtech.jts.geom.Envelope;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

public class LiveOverpassClient implements OverpassClient {
    private final RestClient http;
    private final String url;
    private final ObjectMapper mapper;

    public LiveOverpassClient(RestClient http, String url, ObjectMapper mapper) {
        this.http = http;
        this.url = url;
        this.mapper = mapper;
    }

    @Override
    public List<Route> hikingRoutes(Envelope b) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("data", String.format(Locale.ROOT,
                "[out:json][timeout:60];relation[\"route\"=\"hiking\"][\"name\"](%.5f,%.5f,%.5f,%.5f);out geom;",
                b.getMinY(), b.getMinX(), b.getMaxY(), b.getMaxX()));
        try {
            return http.post().uri(url).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                    .exchange((request, response) -> {
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            throw new IOException("Overpass returned " + response.getStatusCode());
                        }
                        return OverpassParser.parse(mapper, response.getBody());
                    });
        } catch (RuntimeException e) {
            throw new IntegrationException("Overpass is unavailable", e);
        }
    }
}
