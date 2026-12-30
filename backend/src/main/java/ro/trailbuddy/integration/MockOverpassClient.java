package ro.trailbuddy.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.locationtech.jts.geom.Envelope;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;

/** Serves a recorded response through the real parser. */
public class MockOverpassClient implements OverpassClient {
    private final ObjectMapper mapper;

    public MockOverpassClient(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public List<Route> hikingRoutes(Envelope bounds) {
        try (InputStream in = new ClassPathResource("mock/overpass.json").getInputStream()) {
            return OverpassParser.parse(mapper, in).stream()
                    .filter(r -> r.line().getEnvelopeInternal().intersects(bounds)).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
