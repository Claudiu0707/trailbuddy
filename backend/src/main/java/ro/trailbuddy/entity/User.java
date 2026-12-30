package ro.trailbuddy.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "users")
@Getter
@Setter
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String username;
    private String email;
    private String passwordHash;
    private String displayName;
    private String bio;
    private String avatarUrl;
    private String homeLocation;
    @Enumerated(EnumType.STRING)
    private Role role = Role.REGULAR;
    @Enumerated(EnumType.STRING)
    private AccountStatus accountStatus = AccountStatus.ACTIVE;
    private Instant restrictionUntil;
    private Instant banUntil;
    private String banReason;
    private Instant createdAt = Instant.now();
}
