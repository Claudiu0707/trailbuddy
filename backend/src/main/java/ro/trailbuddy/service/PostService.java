package ro.trailbuddy.service;

import lombok.RequiredArgsConstructor;
import org.hibernate.Hibernate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.trailbuddy.config.ApiException;
import ro.trailbuddy.dto.PageDto;
import ro.trailbuddy.dto.PostDtos.*;
import ro.trailbuddy.dto.UserDtos.UserSummary;
import ro.trailbuddy.entity.*;
import ro.trailbuddy.repository.*;
import ro.trailbuddy.security.AuthUser;

import java.time.Clock;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class PostService {
    private final PostRepository posts;
    private final PostLikeRepository likes;
    private final PostCommentRepository comments;
    private final TagRepository tags;
    private final UserService users;
    private final TrailService trails;
    private final Clock clock;

    /** @param me null for guests, who can only open the public and blogs tabs */
    @Transactional(readOnly = true)
    public PageDto<PostDto> feed(AuthUser me, String tab, int page, int size) {
        Long viewer = AuthUser.idOrGuest(me);
        PageRequest request = PageRequest.of(page, size);
        Page<AbstractPost> found = switch (tab) {
            case "buddies" -> {
                if (me == null) {
                    throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Please sign in");
                }
                yield posts.buddyFeed(viewer, request);
            }
            case "public" -> posts.publicFeed(viewer, request);
            case "blogs" -> posts.blogs(viewer, request);
            default -> throw ApiException.badRequest("INVALID_TAB", "tab must be buddies, public or blogs");
        };
        return PageDto.of(found, dtos(found.getContent(), viewer, false));
    }

    @Transactional(readOnly = true)
    public PostDto get(AuthUser me, Long id) {
        Long viewer = AuthUser.idOrGuest(me);
        return dtos(List.of(visible(id, viewer)), viewer, true).getFirst();
    }

    public PostDto createFeedPost(AuthUser me, FeedPostRequest r) {
        FeedPost post = new FeedPost();
        post.setBody(r.body().trim());
        post.setImageUrl(r.imageUrl());
        post.setTrail(r.trailId() == null ? null : trails.get(r.trailId()));
        return save(me, post, r.visibility(), r.tags());
    }

    public PostDto createBlogPost(AuthUser me, BlogPostRequest r) {
        BlogPost post = new BlogPost();
        post.setTitle(r.title().trim());
        post.setSummary(r.summary());
        post.setContent(r.content());
        post.setCoverImageUrl(r.coverImageUrl());
        return save(me, post, r.visibility(), r.tags());
    }

    /** Authors only. Moderators remove posts through the moderation API, which records a reason and can be appealed. */
    public void delete(AuthUser me, Long id) {
        AbstractPost post = visible(id, me.id());
        if (!post.getAuthor().getId().equals(me.id())) {
            throw ApiException.forbidden("You can only delete your own posts");
        }
        post.setDeletedAt(clock.instant());
    }

    public void like(AuthUser me, Long id) {
        visible(id, me.id());
        likes.like(id, me.id());
    }

    public void unlike(AuthUser me, Long id) {
        likes.unlike(id, me.id());
    }

    @Transactional(readOnly = true)
    public PageDto<PostCommentDto> comments(AuthUser me, Long id, int page, int size) {
        Long viewer = AuthUser.idOrGuest(me);
        visible(id, viewer);
        Page<PostComment> found = comments.findVisible(id, viewer, PageRequest.of(page, size));
        return PageDto.of(found, found.stream().map(PostCommentDto::of).toList());
    }

    public PostCommentDto comment(AuthUser me, Long id, PostCommentRequest r) {
        PostComment comment = new PostComment();
        comment.setPost(visible(id, me.id()));
        comment.setAuthor(users.get(me.id()));
        comment.setBody(r.body().trim());
        comment.setCreatedAt(clock.instant());
        return PostCommentDto.of(comments.save(comment));
    }

    /** Allowed for the comment's author, the owner of the post, and moderators. */
    public void deleteComment(AuthUser me, Long id) {
        PostComment comment = comments.findById(id).orElseThrow(() -> ApiException.notFound("Comment"));
        if (!comment.getPost().getAuthor().getId().equals(me.id())) {
            TrailService.requireAuthorOrModerator(me, comment.getAuthor());
        }
        comments.delete(comment);
    }

    private AbstractPost visible(Long id, Long viewer) {
        return posts.findVisible(id, viewer).orElseThrow(() -> ApiException.notFound("Post"));
    }

    private PostDto save(AuthUser me, AbstractPost post, Visibility visibility, List<String> tagNames) {
        post.setAuthor(users.get(me.id()));
        post.setVisibility(visibility == null ? Visibility.PUBLIC : visibility);
        post.setCreatedAt(clock.instant());
        if (tagNames != null && !tagNames.isEmpty()) {
            Set<String> names = tagNames.stream()
                    .map(t -> (t.startsWith("#") ? t.substring(1) : t).toLowerCase(Locale.ROOT))
                    .collect(Collectors.toCollection(TreeSet::new));
            names.forEach(tags::ensure);
            post.setTags(new LinkedHashSet<>(tags.findByNameIn(names)));
        }
        return dtos(List.of(posts.save(post)), me.id(), true).getFirst();
    }

    private List<PostDto> dtos(List<AbstractPost> page, Long viewer, boolean withContent) {
        if (page.isEmpty()) {
            return List.of();
        }
        List<Long> ids = page.stream().map(AbstractPost::getId).toList();
        Map<Long, Long> likeCounts = counts(likes.countByPost(ids));
        Map<Long, Long> commentCounts = counts(comments.countByPost(ids, viewer));
        Set<Long> liked = likes.likedBy(viewer, ids);
        return page.stream().map(p -> {
            Long id = p.getId();
            List<String> tagNames = p.getTags().stream().map(Tag::getName).sorted().toList();
            long likeCount = likeCounts.getOrDefault(id, 0L);
            long commentCount = commentCounts.getOrDefault(id, 0L);
            UserSummary author = UserSummary.of(p.getAuthor());
            return switch (Hibernate.unproxy(p)) {
                case BlogPost b -> new PostDto(id, PostType.BLOG, author, b.getVisibility(), b.getCreatedAt(), null,
                        b.getCoverImageUrl(), null, null, b.getTitle(), b.getSummary(),
                        withContent ? b.getContent() : null, tagNames, likeCount, commentCount, liked.contains(id));
                case FeedPost f -> new PostDto(id, PostType.FEED, author, f.getVisibility(), f.getCreatedAt(),
                        f.getBody(), f.getImageUrl(), f.getTrail() == null ? null : f.getTrail().getId(),
                        f.getTrail() == null ? null : f.getTrail().getName(), null, null, null, tagNames, likeCount,
                        commentCount, liked.contains(id));
                default -> throw new IllegalStateException("Unknown post type");
            };
        }).toList();
    }

    private static Map<Long, Long> counts(List<CountById> rows) {
        return rows.stream().collect(Collectors.toMap(CountById::getId, CountById::getTotal));
    }
}
