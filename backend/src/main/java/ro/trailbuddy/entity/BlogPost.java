package ro.trailbuddy.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "blog_posts")
@DiscriminatorValue("BLOG")
@Getter
@Setter
public class BlogPost extends AbstractPost {
    private String title;
    private String summary;
    private String content;
    private String coverImageUrl;
}
