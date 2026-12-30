package ro.trailbuddy.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "region_weather_status")
@Getter
@Setter
public class RegionWeatherStatus {
    @Id
    private Long regionId;
    private double temperature;
    private double windSpeed;
    private int precipProb;
    private String conditionSummary;
    @Enumerated(EnumType.STRING)
    private WarningLevel warningLevel;
    private String warningMessage;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "forecast_json")
    private List<DailyForecast> forecast = new ArrayList<>();
    private boolean simulated;
    private Instant lastUpdated;
}
