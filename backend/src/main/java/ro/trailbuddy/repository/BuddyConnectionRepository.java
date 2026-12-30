package ro.trailbuddy.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ro.trailbuddy.entity.BuddyConnection;
import ro.trailbuddy.entity.BuddyStatus;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BuddyConnectionRepository extends JpaRepository<BuddyConnection, Long> {
    @Query("""
            select c from BuddyConnection c
            where (c.requester.id = :a and c.addressee.id = :b) or (c.requester.id = :b and c.addressee.id = :a)
            """)
    Optional<BuddyConnection> findBetween(Long a, Long b);

    @Query("""
            select c from BuddyConnection c join fetch c.requester join fetch c.addressee
            where c.status = :status and (c.requester.id = :userId or c.addressee.id = :userId)
            order by c.createdAt desc
            """)
    List<BuddyConnection> findAllOf(Long userId, BuddyStatus status);

    @Query("""
            select c from BuddyConnection c
            where (c.requester.id = :userId and c.addressee.id in :others)
               or (c.addressee.id = :userId and c.requester.id in :others)
            """)
    List<BuddyConnection> findBetween(Long userId, Collection<Long> others);
}
