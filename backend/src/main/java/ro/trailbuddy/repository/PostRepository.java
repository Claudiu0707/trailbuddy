package ro.trailbuddy.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import ro.trailbuddy.entity.AbstractPost;

import java.time.Instant;
import java.util.Optional;

public interface PostRepository extends JpaRepository<AbstractPost, Long> {
    String NOT_BLOCKED = """
             p.deletedAt is null
             and not exists (select 1 from UserBlock b where (b.blocker.id = :viewer and b.blocked = p.author)
                                                          or (b.blocker = p.author and b.blocked.id = :viewer))
            """;
    String BY_BUDDY = """
             exists (select 1 from BuddyConnection c
                     where c.status = ro.trailbuddy.entity.BuddyStatus.ACCEPTED
                       and ((c.requester.id = :viewer and c.addressee = p.author)
                            or (c.addressee.id = :viewer and c.requester = p.author)))
            """;
    /** The single definition of who may see a post. */
    String VISIBLE = NOT_BLOCKED + """
             and (p.author.id = :viewer or p.visibility = ro.trailbuddy.entity.Visibility.PUBLIC
                  or (p.visibility = ro.trailbuddy.entity.Visibility.FRIENDS and
            """ + BY_BUDDY + "))";
    String NEWEST_FIRST = " order by p.createdAt desc, p.id desc";

    @EntityGraph(attributePaths = "author")
    @Query("select p from AbstractPost p where (p.author.id = :viewer or " + BY_BUDDY + ") and " + VISIBLE + NEWEST_FIRST)
    Page<AbstractPost> buddyFeed(Long viewer, Pageable page);

    @EntityGraph(attributePaths = "author")
    @Query("select p from FeedPost p where p.visibility = ro.trailbuddy.entity.Visibility.PUBLIC and " + NOT_BLOCKED
            + NEWEST_FIRST)
    Page<AbstractPost> publicFeed(Long viewer, Pageable page);

    @EntityGraph(attributePaths = "author")
    @Query("select p from BlogPost p where " + VISIBLE + NEWEST_FIRST)
    Page<AbstractPost> blogs(Long viewer, Pageable page);

    @EntityGraph(attributePaths = "author")
    @Query("select p from AbstractPost p where p.id = :id and " + VISIBLE)
    Optional<AbstractPost> findVisible(Long id, Long viewer);

    Optional<AbstractPost> findByIdAndDeletedAtIsNull(Long id);

    /** Posts with an undecided appeal are kept, because the appeal may restore them. */
    @Modifying
    @Query(value = """
            delete from posts p where p.deleted_at < :before
              and not exists (select 1 from moderation_actions m join appeals a on a.action_id = m.id
                              where m.post_id = p.id and a.status = 'PENDING')
            """, nativeQuery = true)
    int purgeDeletedBefore(Instant before);
}
