package ro.trailbuddy.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.locationtech.jts.geom.LineString;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "trails")
@Getter
@Setter
public class Trail {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Region region;
    /** OpenStreetMap relation id for imported trails. */
    private Long osmId;
    private String name;
    private String description;
    private LineString routeLine;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "waypoints_json")
    private List<Waypoint> waypoints = new ArrayList<>();
    /** Null until measured; see ElevationService for the fallbacks. */
    @JdbcTypeCode(SqlTypes.JSON)
    private List<ElevationPoint> elevationProfile;
    @Enumerated(EnumType.STRING)
    private Difficulty difficulty;
    private String marking;
    @Enumerated(EnumType.STRING)
    private TrailStatus status = TrailStatus.OPEN;
    private double lengthKm;
    @Column(name = "elevation_gain_m")
    private Integer elevationGainM;
    @Column(name = "max_altitude_m")
    private Integer maxAltitudeM;
    private Instant archivedAt;
    private Instant createdAt = Instant.now();
}
