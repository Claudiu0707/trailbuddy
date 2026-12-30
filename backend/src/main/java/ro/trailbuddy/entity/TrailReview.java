package ro.trailbuddy.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "trail_reviews")
@Getter
@Setter
public class TrailReview {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Trail trail;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User author;
    private int rating;
    private String body;
    private Instant createdAt = Instant.now();
}
