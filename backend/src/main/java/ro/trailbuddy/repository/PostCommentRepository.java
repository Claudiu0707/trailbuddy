package ro.trailbuddy.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import ro.trailbuddy.entity.PostComment;

import java.util.Collection;
import java.util.List;

public interface PostCommentRepository extends JpaRepository<PostComment, Long> {
    String UNBLOCKED = """
             not exists (select 1 from UserBlock b where (b.blocker.id = :viewer and b.blocked = c.author)
                                                      or (b.blocker = c.author and b.blocked.id = :viewer))
            """;

    @EntityGraph(attributePaths = "author")
    @Query("select c from PostComment c where c.post.id = :postId and " + UNBLOCKED + " order by c.createdAt, c.id")
    Page<PostComment> findVisible(Long postId, Long viewer, Pageable page);

    @Query("select c.post.id as id, count(c) as total from PostComment c where c.post.id in :ids and " + UNBLOCKED
            + " group by c.post.id")
    List<CountById> countByPost(Collection<Long> ids, Long viewer);
}
