package ro.trailbuddy.dto;

import jakarta.validation.constraints.*;
import ro.trailbuddy.dto.UserDtos.UserSummary;
import ro.trailbuddy.entity.PostComment;
import ro.trailbuddy.entity.Visibility;

import java.time.Instant;
import java.util.List;

public final class PostDtos {
    private PostDtos() {}

    private static final String TAG = "^#?[\\p{L}\\p{N}_-]{1,29}$";
    private static final String TAG_MESSAGE = "tags may contain letters, digits, - and _";

    public record FeedPostRequest(@NotBlank @Size(max = 4000) String body,
                                  @Pattern(regexp = UserDtos.UPLOAD_PATTERN, message = "must be an uploaded image")
                                  String imageUrl,
                                  Long trailId, Visibility visibility,
                                  @Size(max = 10) List<@NotNull @Pattern(regexp = TAG, message = TAG_MESSAGE) String> tags) {}

    public record BlogPostRequest(@NotBlank @Size(max = 200) String title, @Size(max = 400) String summary,
                                  @NotBlank @Size(max = 50000) String content,
                                  @Pattern(regexp = UserDtos.UPLOAD_PATTERN, message = "must be an uploaded image")
                                  String coverImageUrl,
                                  Visibility visibility,
                                  @Size(max = 10) List<@NotNull @Pattern(regexp = TAG, message = TAG_MESSAGE) String> tags) {}

    public enum PostType { FEED, BLOG }

    /** Blog {@code content} is only included when a single post is requested. */
    public record PostDto(Long id, PostType type, UserSummary author, Visibility visibility, Instant createdAt,
                          String body, String imageUrl, Long trailId, String trailName,
                          String title, String summary, String content,
                          List<String> tags, long likeCount, long commentCount, boolean likedByMe) {}

    public record PostCommentRequest(@NotBlank @Size(max = 2000) String body) {}

    public record PostCommentDto(Long id, Long postId, UserSummary author, String body, Instant createdAt) {
        public static PostCommentDto of(PostComment c) {
            return new PostCommentDto(c.getId(), c.getPost().getId(), UserSummary.of(c.getAuthor()), c.getBody(),
                    c.getCreatedAt());
        }
    }
}
