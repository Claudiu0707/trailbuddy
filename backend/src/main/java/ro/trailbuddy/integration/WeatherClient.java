package ro.trailbuddy.integration;

import ro.trailbuddy.entity.DailyForecast;

import java.util.List;

public interface WeatherClient {
    /** @param elevationM altitude to forecast for, or null for terrain height */
    Report fetch(double lat, double lng, Integer elevationM);

    /** {@code simulated} marks generated figures, which must never be presented as a real forecast. */
    record Report(double temperature, double windSpeedKmh, int precipProb, String summary,
                  List<DailyForecast> days, boolean simulated) {}
}
