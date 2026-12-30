package ro.trailbuddy.entity;

import java.time.LocalDate;

public record DailyForecast(LocalDate date, double minTemp, double maxTemp, double maxWindKmh, int precipProb,
                            String summary, WarningLevel warningLevel) {}
