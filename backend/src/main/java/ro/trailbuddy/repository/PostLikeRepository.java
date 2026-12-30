package ro.trailbuddy.repository;

import org.springframework.data.jpa.repository.*;
import ro.trailbuddy.entity.PostLike;

import java.util.Collection;
import java.util.List;
import java.util.Set;

public interface PostLikeRepository extends JpaRepository<PostLike, Long> {
    @Modifying
    @Query(value = "insert into post_likes (post_id, user_id) values (:postId, :userId) on conflict do nothing",
            nativeQuery = true)
    void like(Long postId, Long userId);

    @Modifying
    @Query("delete from PostLike l where l.postId = :postId and l.userId = :userId")
    void unlike(Long postId, Long userId);

    @Query("select l.postId as id, count(l) as total from PostLike l where l.postId in :ids group by l.postId")
    List<CountById> countByPost(Collection<Long> ids);

    @Query("select l.postId from PostLike l where l.userId = :userId and l.postId in :ids")
    Set<Long> likedBy(Long userId, Collection<Long> ids);
}
