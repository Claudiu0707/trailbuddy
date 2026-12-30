package ro.trailbuddy.integration;

import ro.trailbuddy.entity.WarningLevel;

/** Colour-coded warnings in the style of ANM, derived from forecast values. Not official ANM bulletins. */
public final class WarningCalculator {
    private WarningCalculator() {}

    public static WarningLevel level(double maxWindKmh, double minTemp, int precipProb, boolean thunderstorm,
                                     boolean heavyPrecipitation) {
        if (maxWindKmh >= 100 || minTemp <= -30) {
            return WarningLevel.RED;
        }
        if (maxWindKmh >= 75 || minTemp <= -20 || (thunderstorm && precipProb >= 60)) {
            return WarningLevel.ORANGE;
        }
        if (maxWindKmh >= 50 || minTemp <= -12 || thunderstorm || (heavyPrecipitation && precipProb >= 60)) {
            return WarningLevel.YELLOW;
        }
        return WarningLevel.NONE;
    }

    /** WMO weather interpretation codes, as used by Open-Meteo. */
    public static boolean isThunderstorm(int code) {
        return code >= 95;
    }

    public static boolean isHeavyPrecipitation(int code) {
        return code == 65 || code == 67 || code == 75 || code == 82 || code == 86;
    }

    public static String describe(int code) {
        return switch (code) {
            case 0 -> "Clear sky";
            case 1 -> "Mostly clear";
            case 2 -> "Partly cloudy";
            case 3 -> "Overcast";
            case 45, 48 -> "Fog";
            case 51, 53, 55 -> "Drizzle";
            case 56, 57, 66, 67 -> "Freezing rain";
            case 61 -> "Light rain";
            case 63 -> "Rain";
            case 65 -> "Heavy rain";
            case 71 -> "Light snow";
            case 73 -> "Snow";
            case 75 -> "Heavy snow";
            case 77 -> "Snow grains";
            case 80, 81 -> "Rain showers";
            case 82 -> "Violent rain showers";
            case 85, 86 -> "Snow showers";
            case 95 -> "Thunderstorm";
            case 96, 99 -> "Thunderstorm with hail";
            default -> "Unknown";
        };
    }
}
