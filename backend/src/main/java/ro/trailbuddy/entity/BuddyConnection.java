package ro.trailbuddy.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "buddy_connections")
@Getter
@Setter
public class BuddyConnection {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User requester;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User addressee;
    @Enumerated(EnumType.STRING)
    private BuddyStatus status = BuddyStatus.PENDING;
    private Instant createdAt = Instant.now();
    private Instant respondedAt;

    public User other(Long userId) {
        return requester.getId().equals(userId) ? addressee : requester;
    }
}
