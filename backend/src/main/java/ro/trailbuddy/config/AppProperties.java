package ro.trailbuddy.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

@ConfigurationProperties("trailbuddy")
public record AppProperties(Jwt jwt, List<String> corsOrigins, String uploadDir, Admin admin,
                            Integrations integrations, Jobs jobs) {

    public record Jwt(String secret, Duration ttl) {}

    public record Admin(String username, String email, String password) {}

    public enum Mode { LIVE, MOCK }

    public record Integrations(String userAgent, Mode weatherMode, Mode overpassMode, Mode elevationMode,
                               Mode geocodingMode, String weatherUrl, String elevationUrl, String overpassUrl,
                               String geocodingUrl) {}

    public record Jobs(boolean enabled, Duration postRetention, Duration resolvedReportRetention) {}
}
