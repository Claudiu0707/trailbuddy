package ro.trailbuddy.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "trail_media")
@Getter
@Setter
public class TrailMedia {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Trail trail;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User author;
    private String url;
    private String caption;
    private Instant createdAt = Instant.now();
}
