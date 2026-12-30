package ro.trailbuddy.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import ro.trailbuddy.entity.AdventureItem;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AdventureItemRepository extends JpaRepository<AdventureItem, Long> {
    /** Row lock: concurrent changes to one item are serialised, so each sees the other's result. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from AdventureItem i where i.id = :id")
    Optional<AdventureItem> findForUpdate(Long id);

    @Query("""
            select i from AdventureItem i left join fetch i.claimedBy left join fetch i.lockedBy left join fetch i.checkedBy
            where i.adventure.id = :adventureId order by i.category, i.id
            """)
    List<AdventureItem> findAllOf(Long adventureId);

    @Query("select i.adventure.id as id, count(i) as total from AdventureItem i where i.adventure.id in :ids group by i.adventure.id")
    List<CountById> countByAdventure(Collection<Long> ids);

    @Query("""
            select i.adventure.id as id, count(i) as total from AdventureItem i
            where i.adventure.id in :ids and i.checked = true group by i.adventure.id
            """)
    List<CountById> countCheckedByAdventure(Collection<Long> ids);

    long countByAdventureId(Long adventureId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update AdventureItem i set i.claimedBy = null where i.adventure.id = :adventureId and i.claimedBy.id = :userId")
    void releaseClaims(Long adventureId, Long userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update AdventureItem i set i.lockedBy = null, i.lockExpiresAt = null
            where i.adventure.id = :adventureId and i.lockedBy.id = :userId
            """)
    void releaseLocks(Long adventureId, Long userId);
}
