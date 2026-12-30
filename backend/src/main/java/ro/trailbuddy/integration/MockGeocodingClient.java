package ro.trailbuddy.integration;

import java.util.List;
import java.util.Locale;

public class MockGeocodingClient implements GeocodingClient {
    private static final List<Place> PLACES = List.of(
            new Place("Bușteni, Prahova", 45.4150, 25.5375), new Place("Sinaia, Prahova", 45.3500, 25.5510),
            new Place("Brașov", 45.6580, 25.6012), new Place("Sibiu", 45.7983, 24.1256),
            new Place("Victoria, Brașov", 45.7300, 24.7020), new Place("Râu de Mori, Hunedoara", 45.4990, 22.8550));

    @Override
    public List<Place> search(String query) {
        String q = query.toLowerCase(Locale.ROOT);
        return PLACES.stream().filter(p -> p.name().toLowerCase(Locale.ROOT).contains(q)).toList();
    }
}
