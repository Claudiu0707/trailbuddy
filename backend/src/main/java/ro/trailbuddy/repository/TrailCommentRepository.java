package ro.trailbuddy.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.trailbuddy.entity.TrailComment;

public interface TrailCommentRepository extends JpaRepository<TrailComment, Long> {
    @EntityGraph(attributePaths = "author")
    Page<TrailComment> findByTrailIdOrderByCreatedAtDescIdDesc(Long trailId, Pageable page);
}
