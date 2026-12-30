package ro.trailbuddy.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import ro.trailbuddy.entity.Appeal;
import ro.trailbuddy.entity.AppealStatus;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AppealRepository extends JpaRepository<Appeal, Long> {
    boolean existsByActionId(Long actionId);

    List<Appeal> findByActionIdIn(Collection<Long> actionIds);

    @EntityGraph(attributePaths = {"action", "action.targetUser", "action.moderator"})
    List<Appeal> findTop200ByStatusOrderByCreatedAt(AppealStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Appeal a where a.id = :id")
    Optional<Appeal> findForUpdate(Long id);
}
