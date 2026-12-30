package ro.trailbuddy.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import ro.trailbuddy.entity.DailyForecast;

import java.net.URI;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class OpenMeteoWeatherClient implements WeatherClient {
    private final RestClient http;
    private final String url;

    public OpenMeteoWeatherClient(RestClient http, String url) {
        this.http = http;
        this.url = url;
    }

    @Override
    public Report fetch(double lat, double lng, Integer elevationM) {
        UriComponentsBuilder uri = UriComponentsBuilder.fromUriString(url)
                .queryParam("latitude", lat).queryParam("longitude", lng)
                .queryParam("current", "temperature_2m,wind_speed_10m,weather_code")
                .queryParam("daily", "weather_code,temperature_2m_max,temperature_2m_min,"
                        + "precipitation_probability_max,wind_gusts_10m_max")
                .queryParam("timezone", "Europe/Bucharest").queryParam("forecast_days", 7);
        if (elevationM != null) {
            uri.queryParam("elevation", elevationM);
        }
        try {
            URI target = uri.encode().build().toUri();
            return parse(http.get().uri(target).retrieve().body(JsonNode.class));
        } catch (RuntimeException e) {
            throw new IntegrationException("Weather service unavailable", e);
        }
    }

    static Report parse(JsonNode root) {
        JsonNode current = root.required("current");
        JsonNode daily = root.required("daily");
        List<DailyForecast> days = new ArrayList<>();
        for (int i = 0; i < daily.required("time").size(); i++) {
            int code = daily.required("weather_code").path(i).asInt();
            double min = daily.required("temperature_2m_min").path(i).asDouble();
            double wind = daily.required("wind_gusts_10m_max").path(i).asDouble();
            int precip = daily.required("precipitation_probability_max").path(i).asInt();
            days.add(new DailyForecast(LocalDate.parse(daily.get("time").get(i).asText()), min,
                    daily.required("temperature_2m_max").path(i).asDouble(), wind, precip,
                    WarningCalculator.describe(code),
                    WarningCalculator.level(wind, min, precip, WarningCalculator.isThunderstorm(code),
                            WarningCalculator.isHeavyPrecipitation(code))));
        }
        if (days.isEmpty()) {
            throw new IllegalArgumentException("Forecast has no days");
        }
        return new Report(current.required("temperature_2m").asDouble(), current.required("wind_speed_10m").asDouble(),
                days.getFirst().precipProb(), WarningCalculator.describe(current.required("weather_code").asInt()),
                days, false);
    }
}
