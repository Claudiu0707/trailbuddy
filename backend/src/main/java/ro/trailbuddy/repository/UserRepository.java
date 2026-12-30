package ro.trailbuddy.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import ro.trailbuddy.entity.Role;
import ro.trailbuddy.entity.User;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);

    Optional<User> findByUsernameOrEmail(String username, String email);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    boolean existsByRole(Role role);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findForUpdate(Long id);

    /** {@code pattern} comes from {@link SearchText#pattern}. */
    @Query("""
            select u from User u
            where (u.username like :pattern escape '!' or lower(function('translate', u.displayName, '"""
            + SearchText.FROM + "', '" + SearchText.TO + "')) like :pattern escape '!') " + """
              and u.id <> :viewerId
              and not exists (select 1 from UserBlock b
                              where (b.blocker.id = :viewerId and b.blocked = u)
                                 or (b.blocker = u and b.blocked.id = :viewerId))
            order by u.username
            """)
    List<User> search(String pattern, Long viewerId, Pageable page);

    @Query("""
            select u.id from User u
            where (u.accountStatus = ro.trailbuddy.entity.AccountStatus.RESTRICTED and u.restrictionUntil <= :now)
               or (u.accountStatus = ro.trailbuddy.entity.AccountStatus.TEMP_BANNED and u.banUntil <= :now)
            """)
    List<Long> findIdsWithExpiredSanction(Instant now);
}
