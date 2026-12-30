package ro.trailbuddy.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "adventures")
@Getter
@Setter
public class Adventure {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User creator;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Region region;
    @ManyToOne(fetch = FetchType.LAZY)
    private Trail trail;
    private String title;
    private String description;
    private String notes;
    private int notesVersion;
    private Instant startAt;
    @Enumerated(EnumType.STRING)
    private AdventureStatus status = AdventureStatus.UPCOMING;
    private Long repeatedFromId;
    private Instant createdAt = Instant.now();
}
