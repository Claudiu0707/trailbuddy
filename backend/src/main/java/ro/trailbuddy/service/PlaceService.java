package ro.trailbuddy.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ro.trailbuddy.dto.TrailDtos.PlaceDto;
import ro.trailbuddy.integration.GeocodingClient;
import ro.trailbuddy.integration.IntegrationException;
import ro.trailbuddy.repository.PlaceRepository;

import java.util.List;

/** Looks in our own data first and only asks the geocoding service when that finds nothing. */
@Service
@RequiredArgsConstructor
@Slf4j
public class PlaceService {
    private final PlaceRepository places;
    private final GeocodingClient geocoding;

    public List<PlaceDto> search(String query) {
        if (query.isBlank()) {
            return List.of();
        }
        List<PlaceDto> local = places.search(query);
        if (!local.isEmpty()) {
            return local;
        }
        try {
            return geocoding.search(query.trim()).stream()
                    .map(p -> new PlaceDto("PLACE", p.name(), p.lat(), p.lng(), null)).toList();
        } catch (IntegrationException e) {
            log.warn("Geocoding failed: {}", e.getCause().toString());
            return List.of();
        }
    }
}
