package ro.trailbuddy.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "hazard_votes")
@Getter
@Setter
public class HazardVote {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long hazardId;
    private Long userId;
    @Enumerated(EnumType.STRING)
    private HazardVoteKind kind;
    private Instant createdAt;
}
