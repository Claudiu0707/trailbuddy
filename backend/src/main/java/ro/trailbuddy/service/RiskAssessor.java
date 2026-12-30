package ro.trailbuddy.service;

import ro.trailbuddy.dto.TrailDtos.RiskDto;
import ro.trailbuddy.dto.TrailDtos.RiskLevel;
import ro.trailbuddy.entity.Difficulty;
import ro.trailbuddy.entity.TrailStatus;
import ro.trailbuddy.entity.WarningLevel;
import ro.trailbuddy.repository.TrailSearchRepository.Row;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Pre-trip risk: a transparent sum of terrain, weather and recent reports. Higher is riskier. */
public final class RiskAssessor {
    private RiskAssessor() {}

    public static RiskDto assess(Row t) {
        List<String> reasons = new ArrayList<>();
        double score = switch (t.difficulty()) {
            case EASY -> 0;
            case MEDIUM -> 6;
            case HARD -> 15;
            case EXPERT -> 25;
        };
        if (score >= 15) {
            reasons.add(t.difficulty() == Difficulty.EXPERT
                    ? "Expert terrain: exposed or technical sections" : "Demanding terrain");
        }
        if (t.status() == TrailStatus.CLOSED) {
            score += 100;
            reasons.addFirst("The trail is closed");
        } else if (t.status() == TrailStatus.WARNING) {
            score += 25;
            reasons.addFirst("The trail has an active warning");
        }
        if (t.weatherWarning() == null) {
            reasons.add("No live weather data: check the forecast yourself");
        } else if (t.weatherWarning() != WarningLevel.NONE) {
            score += switch (t.weatherWarning()) {
                case YELLOW -> 15;
                case ORANGE -> 40;
                case RED -> 80;
                case NONE -> 0;
            };
            reasons.add(capitalise(t.weatherWarning().name()) + " weather warning in " + t.regionName());
        }
        if (t.hazardCount() > 0) {
            score += t.hazardWeight();
            reasons.add(count(t.hazardCount(), "active hazard report") + " on or near the route");
        }
        if (t.wildlifeCount() > 0) {
            score += t.wildlifeWeight();
            reasons.add(count(t.wildlifeCount(), "recent wildlife report") + " within 1 km");
        }
        int total = (int) Math.round(score);
        RiskLevel level = total >= 80 ? RiskLevel.EXTREME : total >= 45 ? RiskLevel.HIGH
                : total >= 20 ? RiskLevel.MODERATE : RiskLevel.LOW;
        return new RiskDto(level, total, reasons);
    }

    private static String count(int n, String what) {
        return n + " " + what + (n == 1 ? "" : "s");
    }

    private static String capitalise(String word) {
        return word.charAt(0) + word.substring(1).toLowerCase(Locale.ROOT);
    }
}
