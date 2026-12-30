package ro.trailbuddy.integration;

import java.util.List;

public interface GeocodingClient {
    List<Place> search(String query);

    record Place(String name, double lat, double lng) {}
}
