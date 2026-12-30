package ro.trailbuddy.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "notifications")
@Getter
@Setter
public class Notification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User recipient;
    @ManyToOne(fetch = FetchType.LAZY)
    private User actor;
    @Enumerated(EnumType.STRING)
    private NotificationType type;
    private String message;
    private String referenceType;
    private Long referenceId;
    private Instant readAt;
    private Instant createdAt = Instant.now();
}
