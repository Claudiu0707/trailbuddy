package ro.trailbuddy.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import ro.trailbuddy.entity.Difficulty;
import ro.trailbuddy.entity.TrailStatus;
import ro.trailbuddy.entity.WarningLevel;

import java.util.*;

/** Read model for trail lists: one row per trail with its ratings and nearby safety reports aggregated. */
@Repository
@RequiredArgsConstructor
public class TrailSearchRepository {
    /** Reports count towards a trail when they are linked to it or this close to its route. */
    private static final int HAZARD_RADIUS_M = 500;
    private static final int WILDLIFE_RADIUS_M = 1000;

    private final NamedParameterJdbcTemplate jdbc;

    public record Filter(Long regionId, List<Difficulty> difficulties, Double minLen, Double maxLen,
                         Integer maxElevGain, String marking, boolean openOnly, String text) {
        public static final Filter ALL = new Filter(null, null, null, null, null, null, false, null);
    }

    public record Row(long id, long regionId, String regionName, String name, Difficulty difficulty, String marking,
                      TrailStatus status, double lengthKm, Integer elevationGainM, Integer maxAltitudeM,
                      Double averageRating, int reviewCount, String coverUrl, int hazardCount, double hazardWeight,
                      int wildlifeCount, double wildlifeWeight, WarningLevel weatherWarning) {}

    public List<Row> search(Filter f) {
        StringBuilder where = new StringBuilder("t.archived_at IS NULL");
        MapSqlParameterSource params = new MapSqlParameterSource();
        add(where, params, "t.region_id = :region", "region", f.regionId());
        add(where, params, "t.difficulty IN (:difficulties)", "difficulties",
                f.difficulties() == null || f.difficulties().isEmpty() ? null
                        : f.difficulties().stream().map(Enum::name).toList());
        add(where, params, "t.length_km >= :minLen", "minLen", f.minLen());
        add(where, params, "t.length_km <= :maxLen", "maxLen", f.maxLen());
        add(where, params, "t.elevation_gain_m <= :gain", "gain", f.maxElevGain());
        add(where, params, "t.marking ILIKE :marking ESCAPE '!'", "marking", like(f.marking()));
        add(where, params, "lower(translate(t.name, '" + SearchText.FROM + "', '" + SearchText.TO + "')) LIKE :text ESCAPE '!'",
                "text", f.text() == null || f.text().isBlank() ? null : SearchText.pattern(f.text()));
        if (f.openOnly()) {
            where.append(" AND t.status = 'OPEN'");
        }
        return query(where.toString(), params);
    }

    public Optional<Row> findOne(long trailId) {
        return query("t.archived_at IS NULL AND t.id = :id", new MapSqlParameterSource("id", trailId))
                .stream().findFirst();
    }

    /** Routes reduced to roughly 30 m accuracy for overview maps, as [lat, lng] pairs keyed by trail id. */
    public Map<Long, List<double[]>> simplifiedRoutes(Collection<Long> trailIds) {
        Map<Long, List<double[]>> routes = new HashMap<>();
        if (!trailIds.isEmpty()) {
            jdbc.query("""
                    SELECT t.id, ST_Y(p.geom) AS lat, ST_X(p.geom) AS lng
                    FROM trails t, ST_DumpPoints(ST_SimplifyPreserveTopology(t.route_line, 0.0003)) p
                    WHERE t.id IN (:ids) ORDER BY t.id, p.path
                    """, new MapSqlParameterSource("ids", trailIds), rs -> {
                routes.computeIfAbsent(rs.getLong("id"), k -> new ArrayList<>())
                        .add(new double[]{rs.getDouble("lat"), rs.getDouble("lng")});
            });
        }
        return routes;
    }

    private List<Row> query(String where, MapSqlParameterSource params) {
        params.addValue("hazardRadius", HAZARD_RADIUS_M).addValue("wildlifeRadius", WILDLIFE_RADIUS_M);
        return jdbc.query("""
                SELECT t.id, t.region_id, r.name AS region_name, t.name, t.difficulty, t.marking, t.status, t.length_km,
                       t.elevation_gain_m, t.max_altitude_m, rev.average, rev.reviews, cover.url AS cover_url,
                       hz.reports AS hazards, hz.weight AS hazard_weight,
                       an.reports AS animals, an.weight AS animal_weight, w.warning_level
                FROM trails t
                JOIN regions r ON r.id = t.region_id
                LEFT JOIN region_weather_status w ON w.region_id = t.region_id AND NOT w.simulated
                CROSS JOIN LATERAL (SELECT avg(rating)::float8 AS average, count(*) AS reviews
                                    FROM trail_reviews WHERE trail_id = t.id) rev
                LEFT JOIN LATERAL (SELECT url FROM trail_media WHERE trail_id = t.id
                                   ORDER BY created_at DESC, id DESC LIMIT 1) cover ON TRUE
                CROSS JOIN LATERAL (
                    SELECT count(*) AS reports,
                           coalesce(sum(h.freshness * CASE h.hazard_type
                               WHEN 'AVALANCHE_RISK' THEN 40 WHEN 'LANDSLIDE' THEN 30 WHEN 'DAMAGED_BRIDGE' THEN 20
                               WHEN 'FLOODED_PATH' THEN 18 ELSE 8 END), 0) AS weight
                    FROM trail_hazard_reports h
                    WHERE h.archived_at IS NULL AND NOT h.resolved
                      AND (h.trail_id = t.id
                           OR ST_DWithin(h.location::geography, t.route_line::geography, :hazardRadius))) hz
                CROSS JOIN LATERAL (
                    SELECT count(*) AS reports,
                           coalesce(sum(a.freshness * CASE a.activity_level
                               WHEN 'ATTACK' THEN 45 WHEN 'VISUAL' THEN 15 ELSE 6 END), 0) AS weight
                    FROM animal_activities a
                    WHERE a.archived_at IS NULL
                      AND (a.trail_id = t.id
                           OR ST_DWithin(a.location::geography, t.route_line::geography, :wildlifeRadius))) an
                WHERE\s""" + where + " ORDER BY t.name, t.id", params, (rs, i) -> new Row(
                rs.getLong("id"), rs.getLong("region_id"), rs.getString("region_name"), rs.getString("name"),
                Difficulty.valueOf(rs.getString("difficulty")), rs.getString("marking"),
                TrailStatus.valueOf(rs.getString("status")), rs.getDouble("length_km"),
                rs.getObject("elevation_gain_m", Integer.class), rs.getObject("max_altitude_m", Integer.class),
                rs.getObject("average", Double.class), rs.getInt("reviews"), rs.getString("cover_url"),
                rs.getInt("hazards"), rs.getDouble("hazard_weight"), rs.getInt("animals"),
                rs.getDouble("animal_weight"),
                rs.getString("warning_level") == null ? null : WarningLevel.valueOf(rs.getString("warning_level"))));
    }

    /** {@code condition} is always one of the constants above; user input only ever travels as a bound parameter. */
    private static void add(StringBuilder where, MapSqlParameterSource params, String condition, String name,
                            Object value) {
        if (value != null) {
            where.append(" AND ").append(condition);
            params.addValue(name, value);
        }
    }

    private static String like(String text) {
        return text == null || text.isBlank() ? null
                : "%" + text.trim().replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }
}
