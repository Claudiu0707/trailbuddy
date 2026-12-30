package ro.trailbuddy.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.locationtech.jts.geom.Point;

import java.time.Instant;

@Entity
@Table(name = "trail_hazard_reports")
@Getter
@Setter
public class TrailHazardReport {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    private Trail trail;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User reporter;
    @Enumerated(EnumType.STRING)
    private HazardType hazardType;
    private String description;
    private String photoUrl;
    private Point location;
    private int confirmationsCount;
    private int bumpCount;
    private int notSeenCount;
    private boolean resolved;
    private Instant resolvedAt;
    private Instant lastConfirmedAt = Instant.now();
    /** 1 when just confirmed, decaying towards 0; see SafetyService. */
    private double freshness = 1;
    private Instant archivedAt;
    private Instant createdAt = Instant.now();
}
