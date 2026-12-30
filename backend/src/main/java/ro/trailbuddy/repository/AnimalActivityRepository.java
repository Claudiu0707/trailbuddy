package ro.trailbuddy.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import ro.trailbuddy.entity.AnimalActivity;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface AnimalActivityRepository extends JpaRepository<AnimalActivity, Long> {
    @Query(value = """
            select * from animal_activities a where a.archived_at is null
            order by a.freshness desc, a.id desc limit 500
            """, nativeQuery = true)
    List<AnimalActivity> findActive();

    @Query(value = """
            select * from animal_activities a
            where a.archived_at is null
              and ST_DWithin(a.location::geography, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography, :meters)
            order by a.freshness desc, a.id desc limit 500
            """, nativeQuery = true)
    List<AnimalActivity> findActiveWithin(double lat, double lng, double meters);

    @Query(value = """
            select a.* from animal_activities a join trails t on t.id = :trailId
            where a.archived_at is null
              and (a.trail_id = t.id or ST_DWithin(a.location::geography, t.route_line::geography, :meters))
            order by a.freshness desc, a.id desc limit 200
            """, nativeQuery = true)
    List<AnimalActivity> findActiveNearTrail(Long trailId, double meters);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AnimalActivity a where a.id = :id and a.archivedAt is null")
    Optional<AnimalActivity> findForUpdate(Long id);

    /** @return 1 if this user had not confirmed the sighting before */
    @Modifying
    @Query(value = """
            insert into animal_confirmations (activity_id, user_id) values (:id, :userId) on conflict do nothing
            """, nativeQuery = true)
    int addConfirmation(Long id, Long userId);

    /** Same decay as hazards; animals move on, so sightings age faster (attacks more slowly). */
    @Modifying
    @Query(value = """
            update animal_activities set freshness =
                power(0.5, greatest(0, extract(epoch from (cast(:now as timestamptz) - last_confirmed_at))) / 86400
                    / (case activity_level when 'ATTACK' then 14 when 'VISUAL' then 4 else 6 end
                       * (1 + 0.1 * least(confirmations_count, 10))))
            where archived_at is null
            """, nativeQuery = true)
    int decay(Instant now);

    @Modifying
    @Query(value = """
            update animal_activities set archived_at = :now where archived_at is null and freshness < :minFreshness
            """, nativeQuery = true)
    int archiveStale(Instant now, double minFreshness);
}
