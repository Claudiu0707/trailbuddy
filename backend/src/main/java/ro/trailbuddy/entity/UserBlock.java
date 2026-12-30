package ro.trailbuddy.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "user_blocks")
@Getter
@Setter
public class UserBlock {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User blocker;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User blocked;
    private Instant createdAt = Instant.now();
}
