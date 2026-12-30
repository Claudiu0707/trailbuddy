package ro.trailbuddy.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.ClientHttpRequestFactorySettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;
import ro.trailbuddy.config.AppProperties;
import ro.trailbuddy.config.AppProperties.Mode;

import java.time.Clock;
import java.time.Duration;

@Configuration
class IntegrationConfig {
    private final AppProperties.Integrations settings;

    IntegrationConfig(AppProperties properties) {
        this.settings = properties.integrations();
    }

    @Bean
    WeatherClient weatherClient(Clock clock) {
        return settings.weatherMode() == Mode.LIVE
                ? new OpenMeteoWeatherClient(http(8), settings.weatherUrl()) : new MockWeatherClient(clock);
    }

    @Bean
    ElevationClient elevationClient() {
        return settings.elevationMode() == Mode.LIVE
                ? new OpenMeteoElevationClient(http(8), settings.elevationUrl()) : new MockElevationClient();
    }

    @Bean
    OverpassClient overpassClient(ObjectMapper mapper) {
        return settings.overpassMode() == Mode.LIVE
                ? new LiveOverpassClient(http(90), settings.overpassUrl(), mapper) : new MockOverpassClient(mapper);
    }

    @Bean
    GeocodingClient geocodingClient() {
        return settings.geocodingMode() == Mode.LIVE
                ? new NominatimGeocodingClient(http(8), settings.geocodingUrl()) : new MockGeocodingClient();
    }

    private RestClient http(int readTimeoutSeconds) {
        return RestClient.builder()
                .defaultHeader(HttpHeaders.USER_AGENT, settings.userAgent())
                .requestFactory(ClientHttpRequestFactoryBuilder.jdk().build(ClientHttpRequestFactorySettings.defaults()
                        .withConnectTimeout(Duration.ofSeconds(5))
                        .withReadTimeout(Duration.ofSeconds(readTimeoutSeconds))))
                .build();
    }
}
