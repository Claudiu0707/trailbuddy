package ro.trailbuddy.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ro.trailbuddy.entity.AdventureParticipation;
import ro.trailbuddy.entity.ParticipationStatus;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AdventureParticipationRepository extends JpaRepository<AdventureParticipation, Long> {
    Optional<AdventureParticipation> findByAdventureIdAndUserId(Long adventureId, Long userId);

    @Query("select p from AdventureParticipation p join fetch p.user where p.adventure.id = :adventureId order by p.id")
    List<AdventureParticipation> findAllOf(Long adventureId);

    @Query("""
            select p from AdventureParticipation p join fetch p.adventure a join fetch a.creator join fetch a.region
            left join fetch a.trail
            where p.user.id = :userId and p.status in :statuses
            order by a.startAt
            """)
    List<AdventureParticipation> findMine(Long userId, List<ParticipationStatus> statuses);

    @Query("""
            select p from AdventureParticipation p join fetch p.user join fetch p.adventure a
            where a.region.id = :regionId and a.status = ro.trailbuddy.entity.AdventureStatus.UPCOMING
              and a.startAt between :from and :to
              and p.status = ro.trailbuddy.entity.ParticipationStatus.ACCEPTED
            """)
    List<AdventureParticipation> findAcceptedInRegion(Long regionId, Instant from, Instant to);

    @Query("""
            select p.adventure.id as id, count(p) as total from AdventureParticipation p
            where p.adventure.id in :ids and p.status = ro.trailbuddy.entity.ParticipationStatus.ACCEPTED
            group by p.adventure.id
            """)
    List<CountById> countAccepted(Collection<Long> ids);
}
