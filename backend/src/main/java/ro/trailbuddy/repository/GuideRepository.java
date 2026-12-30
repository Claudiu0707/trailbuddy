package ro.trailbuddy.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.trailbuddy.entity.Guide;

import java.util.List;

public interface GuideRepository extends JpaRepository<Guide, Long> {
    List<Guide> findAllByOrderByPosition();
}
