package ro.trailbuddy.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.trailbuddy.entity.HazardVote;
import ro.trailbuddy.entity.HazardVoteKind;

import java.util.Optional;

public interface HazardVoteRepository extends JpaRepository<HazardVote, Long> {
    Optional<HazardVote> findByHazardIdAndUserIdAndKind(Long hazardId, Long userId, HazardVoteKind kind);
}
