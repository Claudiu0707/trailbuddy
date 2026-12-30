package ro.trailbuddy.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import ro.trailbuddy.entity.TrailHazardReport;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface HazardReportRepository extends JpaRepository<TrailHazardReport, Long> {
    @Query(value = """
            select * from trail_hazard_reports h
            where h.archived_at is null and not h.resolved
            order by h.freshness desc, h.bump_count desc, h.id desc limit 500
            """, nativeQuery = true)
    List<TrailHazardReport> findActive();

    @Query(value = """
            select * from trail_hazard_reports h
            where h.archived_at is null and not h.resolved
              and ST_DWithin(h.location::geography, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography, :meters)
            order by h.freshness desc, h.bump_count desc, h.id desc limit 500
            """, nativeQuery = true)
    List<TrailHazardReport> findActiveWithin(double lat, double lng, double meters);

    @Query(value = """
            select h.* from trail_hazard_reports h join trails t on t.id = :trailId
            where h.archived_at is null and not h.resolved
              and (h.trail_id = t.id or ST_DWithin(h.location::geography, t.route_line::geography, :meters))
            order by h.freshness desc, h.bump_count desc, h.id desc limit 200
            """, nativeQuery = true)
    List<TrailHazardReport> findActiveNearTrail(Long trailId, double meters);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from TrailHazardReport h where h.id = :id and h.archivedAt is null")
    Optional<TrailHazardReport> findForUpdate(Long id);

    /**
     * Exponential decay since the last confirmation. Half-lives reflect how long each hazard tends to last;
     * every confirmation (up to ten) makes a report 10% more durable, every "not seen" cuts it by 40%.
     */
    @Modifying
    @Query(value = """
            update trail_hazard_reports set freshness =
                power(0.5, greatest(0, extract(epoch from (cast(:now as timestamptz) - last_confirmed_at))) / 86400
                    / (case hazard_type when 'AVALANCHE_RISK' then 2 when 'FLOODED_PATH' then 3
                                        when 'FALLEN_TREE' then 21 else 30 end
                       * (1 + 0.1 * least(confirmations_count, 10))))
                * power(0.6, not_seen_count)
            where archived_at is null
            """, nativeQuery = true)
    int decay(Instant now);

    @Modifying
    @Query(value = """
            update trail_hazard_reports set archived_at = :now
            where archived_at is null and (freshness < :minFreshness or (resolved and resolved_at < :resolvedBefore))
            """, nativeQuery = true)
    int archiveStale(Instant now, double minFreshness, Instant resolvedBefore);
}
