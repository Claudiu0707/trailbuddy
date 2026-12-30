package ro.trailbuddy.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ro.trailbuddy.entity.UserBlock;

import java.util.List;
import java.util.Optional;

public interface UserBlockRepository extends JpaRepository<UserBlock, Long> {
    Optional<UserBlock> findByBlockerIdAndBlockedId(Long blockerId, Long blockedId);

    @Query("select b from UserBlock b join fetch b.blocked where b.blocker.id = :blockerId order by b.createdAt desc")
    List<UserBlock> findAllByBlocker(Long blockerId);

    /** True when either user has blocked the other. */
    @Query("""
            select count(b) > 0 from UserBlock b
            where (b.blocker.id = :a and b.blocked.id = :b) or (b.blocker.id = :b and b.blocked.id = :a)
            """)
    boolean existsBetween(Long a, Long b);
}
