package ro.trailbuddy.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ro.trailbuddy.entity.Trail;

import java.util.Optional;

public interface TrailRepository extends JpaRepository<Trail, Long> {
    @EntityGraph(attributePaths = "region")
    Optional<Trail> findByIdAndArchivedAtIsNull(Long id);

    Optional<Trail> findByOsmId(Long osmId);

    /** Closest trail within {@code maxMeters} of a point, measured on the spheroid. */
    @Query(value = """
            select t.id from trails t
            where t.archived_at is null
              and ST_DWithin(t.route_line::geography, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography, :maxMeters)
            order by ST_Distance(t.route_line::geography, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography)
            limit 1
            """, nativeQuery = true)
    Optional<Long> findNearestId(double lat, double lng, double maxMeters);
}
