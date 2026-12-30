package ro.trailbuddy.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "feed_posts")
@DiscriminatorValue("FEED")
@Getter
@Setter
public class FeedPost extends AbstractPost {
    private String body;
    private String imageUrl;
    @ManyToOne(fetch = FetchType.LAZY)
    private Trail trail;
}
