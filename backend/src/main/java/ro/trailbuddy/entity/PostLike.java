package ro.trailbuddy.entity;

import jakarta.persistence.*;
import lombok.Getter;

import java.time.Instant;

/** Written with an idempotent native insert, see PostLikeRepository. */
@Entity
@Table(name = "post_likes")
@Getter
public class PostLike {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long postId;
    private Long userId;
    private Instant createdAt;
}
