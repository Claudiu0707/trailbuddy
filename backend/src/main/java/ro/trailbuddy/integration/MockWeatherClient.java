package ro.trailbuddy.integration;

import ro.trailbuddy.entity.DailyForecast;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

/** Offline fallback: the same place always gets the same pattern. Always flagged as simulated. */
public class MockWeatherClient implements WeatherClient {
    private static final int[] CODES = {1, 2, 3, 61, 2, 0, 80};
    private final Clock clock;

    public MockWeatherClient(Clock clock) {
        this.clock = clock;
    }

    @Override
    public Report fetch(double lat, double lng, Integer elevationM) {
        int seed = (int) Math.floorMod(Math.round(lat * 10) * 31 + Math.round(lng * 10), 7L);
        double base = 18 - (elevationM == null ? 1000 : elevationM) * 0.0065;
        LocalDate today = LocalDate.now(clock);
        List<DailyForecast> days = IntStream.range(0, 7).mapToObj(i -> {
            int code = CODES[(seed + i) % CODES.length];
            double min = Math.round(base - 6 + i % 3);
            double wind = 20 + (seed * 7 + i * 11) % 40;
            int precip = code >= 50 ? 65 : 10 + (seed + i) % 4 * 5;
            return new DailyForecast(today.plusDays(i), min, min + 9, wind, precip, WarningCalculator.describe(code),
                    WarningCalculator.level(wind, min, precip, false, false));
        }).toList();
        DailyForecast first = days.getFirst();
        return new Report(first.minTemp() + 5, first.maxWindKmh() / 2, first.precipProb(), first.summary(), days, true);
    }
}
