package ro.trailbuddy.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "adventure_items")
@Getter
@Setter
public class AdventureItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Adventure adventure;
    private String category;
    private String name;
    private int quantity = 1;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "claimed_by")
    private User claimedBy;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "locked_by")
    private User lockedBy;
    private Instant lockExpiresAt;
    private boolean checked;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "checked_by")
    private User checkedBy;
    private Instant createdAt = Instant.now();

    /** The user currently holding an unexpired lock, or null. */
    public User activeLockHolder(Instant now) {
        return lockedBy != null && lockExpiresAt != null && lockExpiresAt.isAfter(now) ? lockedBy : null;
    }
}
