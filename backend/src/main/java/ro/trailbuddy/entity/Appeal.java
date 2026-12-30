package ro.trailbuddy.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "appeals")
@Getter
@Setter
public class Appeal {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    private ModerationAction action;
    private String message;
    @Enumerated(EnumType.STRING)
    private AppealStatus status = AppealStatus.PENDING;
    private String resolutionNote;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolved_by")
    private User resolvedBy;
    private Instant resolvedAt;
    private Instant createdAt;
}
