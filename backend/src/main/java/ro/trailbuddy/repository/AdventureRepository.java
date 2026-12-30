package ro.trailbuddy.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import ro.trailbuddy.entity.Adventure;

import java.time.Instant;
import java.util.Optional;

public interface AdventureRepository extends JpaRepository<Adventure, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Adventure a where a.id = :id")
    Optional<Adventure> findForUpdate(Long id);

    @Modifying
    @Query("""
            update Adventure a set a.status = ro.trailbuddy.entity.AdventureStatus.ARCHIVED
            where a.status = ro.trailbuddy.entity.AdventureStatus.UPCOMING and a.startAt < :before
            """)
    int archiveStartedBefore(Instant before);
}
