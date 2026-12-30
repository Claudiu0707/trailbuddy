package ro.trailbuddy.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import ro.trailbuddy.dto.TrailDtos.PlaceDto;

import java.util.List;

/** Name lookup over our own regions, trails and waypoints. */
@Repository
@RequiredArgsConstructor
public class PlaceRepository {
    private final NamedParameterJdbcTemplate jdbc;

    /** Ignores Romanian diacritics, so "Balea" finds "Bâlea". */
    public List<PlaceDto> search(String text) {
        String escaped = text.trim().replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return jdbc.query("""
                WITH places AS (
                    SELECT 1 AS rank, 'REGION' AS kind, name, ST_PointOnSurface(boundary) AS geom, NULL::bigint AS trail_id
                    FROM regions
                    UNION ALL
                    SELECT 2, 'TRAIL', name, ST_StartPoint(route_line), id FROM trails WHERE archived_at IS NULL
                    UNION ALL
                    SELECT 3, 'WAYPOINT', w ->> 'name',
                           ST_SetSRID(ST_MakePoint((w ->> 'lng')::float8, (w ->> 'lat')::float8), 4326), t.id
                    FROM trails t, jsonb_array_elements(t.waypoints_json) w WHERE t.archived_at IS NULL)
                SELECT DISTINCT ON (rank, name) kind, name, ST_Y(geom) AS lat, ST_X(geom) AS lng, trail_id FROM places
                WHERE translate(lower(name), 'ăâîșțşţ', 'aaistst')
                      LIKE translate(lower(:pattern), 'ăâîșțşţ', 'aaistst') ESCAPE '!'
                ORDER BY rank, name LIMIT 8
                """, new MapSqlParameterSource("pattern", "%" + escaped + "%"), (rs, i) -> new PlaceDto(
                rs.getString("kind"), rs.getString("name"), rs.getDouble("lat"), rs.getDouble("lng"),
                rs.getObject("trail_id", Long.class)));
    }
}
