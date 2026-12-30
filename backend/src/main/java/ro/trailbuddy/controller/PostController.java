package ro.trailbuddy.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ro.trailbuddy.dto.PageDto;
import ro.trailbuddy.dto.PostDtos.*;
import ro.trailbuddy.security.AuthUser;
import ro.trailbuddy.service.PostService;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
class PostController {
    private final PostService posts;

    @GetMapping("/feed")
    PageDto<PostDto> feed(@AuthenticationPrincipal AuthUser me, @RequestParam(defaultValue = "public") String tab,
                          @RequestParam(defaultValue = "0") @Min(0) int page,
                          @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return posts.feed(me, tab, page, size);
    }

    @GetMapping("/posts/{id}")
    PostDto get(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return posts.get(me, id);
    }

    @PostMapping("/posts/feed")
    @ResponseStatus(HttpStatus.CREATED)
    PostDto createFeedPost(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody FeedPostRequest request) {
        return posts.createFeedPost(me, request);
    }

    @PostMapping("/posts/blog")
    @ResponseStatus(HttpStatus.CREATED)
    PostDto createBlogPost(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody BlogPostRequest request) {
        return posts.createBlogPost(me, request);
    }

    @DeleteMapping("/posts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        posts.delete(me, id);
    }

    @PostMapping("/posts/{id}/like")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void like(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        posts.like(me, id);
    }

    @DeleteMapping("/posts/{id}/like")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unlike(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        posts.unlike(me, id);
    }

    @GetMapping("/posts/{id}/comments")
    PageDto<PostCommentDto> comments(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                     @RequestParam(defaultValue = "0") @Min(0) int page,
                                     @RequestParam(defaultValue = "50") @Min(1) @Max(100) int size) {
        return posts.comments(me, id, page, size);
    }

    @PostMapping("/posts/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    PostCommentDto comment(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                           @Valid @RequestBody PostCommentRequest request) {
        return posts.comment(me, id, request);
    }

    @DeleteMapping("/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteComment(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        posts.deleteComment(me, id);
    }
}
