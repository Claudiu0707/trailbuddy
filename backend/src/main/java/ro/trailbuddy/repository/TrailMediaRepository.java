package ro.trailbuddy.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.trailbuddy.entity.TrailMedia;

public interface TrailMediaRepository extends JpaRepository<TrailMedia, Long> {
    @EntityGraph(attributePaths = "author")
    Page<TrailMedia> findByTrailIdOrderByCreatedAtDescIdDesc(Long trailId, Pageable page);
}
