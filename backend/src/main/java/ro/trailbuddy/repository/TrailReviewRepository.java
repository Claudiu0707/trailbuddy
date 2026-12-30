package ro.trailbuddy.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.trailbuddy.entity.TrailReview;

import java.util.Optional;
public interface TrailReviewRepository extends JpaRepository<TrailReview, Long> {
    @EntityGraph(attributePaths = "author")
    Page<TrailReview> findByTrailIdOrderByCreatedAtDescIdDesc(Long trailId, Pageable page);

    Optional<TrailReview> findByTrailIdAndAuthorId(Long trailId, Long authorId);
}
