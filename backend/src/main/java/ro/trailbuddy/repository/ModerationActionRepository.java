package ro.trailbuddy.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import ro.trailbuddy.entity.ModerationAction;

import java.time.Instant;
import java.util.List;

public interface ModerationActionRepository extends JpaRepository<ModerationAction, Long> {
    /** Sanctions currently in force against a user (post removals are not sanctions on the account). */
    @Query("""
            select a from ModerationAction a
            where a.targetUser.id = :userId and a.revokedAt is null
              and a.type <> ro.trailbuddy.entity.ModerationActionType.REMOVE_POST
              and (a.expiresAt is null or a.expiresAt > :now)
            """)
    List<ModerationAction> findInForce(Long userId, Instant now);

    @EntityGraph(attributePaths = {"moderator", "targetUser"})
    Page<ModerationAction> findAllByOrderByCreatedAtDescIdDesc(Pageable page);

    @EntityGraph(attributePaths = {"moderator", "targetUser"})
    List<ModerationAction> findTop50ByTargetUserIdOrderByCreatedAtDescIdDesc(Long userId);
}
