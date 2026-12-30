package ro.trailbuddy.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "moderation_actions")
@Getter
@Setter
public class ModerationAction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Enumerated(EnumType.STRING)
    private ModerationActionType type;
    @ManyToOne(fetch = FetchType.LAZY)
    private User moderator;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User targetUser;
    @ManyToOne(fetch = FetchType.LAZY)
    private AbstractPost post;
    private String reason;
    private Instant expiresAt;
    private Instant revokedAt;
    private Instant createdAt;
}
