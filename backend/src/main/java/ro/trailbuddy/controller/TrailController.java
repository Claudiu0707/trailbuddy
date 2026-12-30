package ro.trailbuddy.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ro.trailbuddy.config.ApiException;
import ro.trailbuddy.dto.PageDto;
import ro.trailbuddy.dto.TrailDtos.*;
import ro.trailbuddy.entity.Difficulty;
import ro.trailbuddy.repository.TrailSearchRepository.Filter;
import ro.trailbuddy.security.AuthUser;
import ro.trailbuddy.service.ElevationService;
import ro.trailbuddy.service.TrailService;

import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/v1/trails")
@RequiredArgsConstructor
class TrailController {
    private final TrailService trails;
    private final ElevationService elevation;

    @GetMapping
    PageDto<TrailSummary> list(@RequestParam(required = false) Long region,
                               @RequestParam(required = false) List<Difficulty> difficulty,
                               @RequestParam(required = false) @PositiveOrZero Double minLen,
                               @RequestParam(required = false) @PositiveOrZero Double maxLen,
                               @RequestParam(required = false) @PositiveOrZero Integer elevGain,
                               @RequestParam(required = false) @Size(max = 60) String marking,
                               @RequestParam(defaultValue = "false") boolean openOnly,
                               @RequestParam(required = false) @Size(max = 100) String q,
                               @RequestParam(defaultValue = "name") String sort,
                               @RequestParam(defaultValue = "0") @Min(0) int page,
                               @RequestParam(defaultValue = "50") @Min(1) @Max(100) int size) {
        return trails.list(new Filter(region, difficulty, minLen, maxLen, elevGain, marking, openOnly, q),
                sort(sort), page, size);
    }

    @GetMapping("/{id}")
    TrailDetail detail(@PathVariable Long id) {
        return trails.detail(id);
    }

    @GetMapping("/{id}/elevation")
    ElevationDto elevation(@PathVariable Long id) {
        return elevation.profile(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    @ResponseStatus(HttpStatus.CREATED)
    TrailDetail create(@Valid @RequestBody TrailRequest request) {
        return trails.detail(trails.create(request));
    }

    /** Moderators may patch too, so that a dangerous trail can be closed quickly. */
    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMINISTRATOR')")
    TrailDetail patch(@PathVariable Long id, @Valid @RequestBody TrailPatch patch) {
        trails.patch(id, patch);
        return trails.detail(id);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void archive(@PathVariable Long id) {
        trails.archive(id);
    }

    @PostMapping("/sync/overpass")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    OverpassSyncResult sync(@Valid @RequestBody OverpassSyncRequest request) {
        return trails.syncOverpass(request);
    }

    @GetMapping("/{id}/reviews")
    PageDto<ReviewDto> reviews(@PathVariable Long id, @RequestParam(defaultValue = "0") @Min(0) int page,
                               @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return trails.reviews(id, page, size);
    }

    @PostMapping("/{id}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    ReviewDto review(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                     @Valid @RequestBody ReviewRequest request) {
        return trails.review(me, id, request);
    }

    @DeleteMapping("/{id}/reviews/{reviewId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteReview(@AuthenticationPrincipal AuthUser me, @PathVariable Long id, @PathVariable Long reviewId) {
        trails.deleteReview(me, id, reviewId);
    }

    @GetMapping("/{id}/comments")
    PageDto<CommentDto> comments(@PathVariable Long id, @RequestParam(defaultValue = "0") @Min(0) int page,
                                 @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return trails.comments(id, page, size);
    }

    @PostMapping("/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    CommentDto comment(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                       @Valid @RequestBody CommentRequest request) {
        return trails.comment(me, id, request);
    }

    @DeleteMapping("/{id}/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteComment(@AuthenticationPrincipal AuthUser me, @PathVariable Long id, @PathVariable Long commentId) {
        trails.deleteComment(me, id, commentId);
    }

    @GetMapping("/{id}/media")
    PageDto<MediaDto> media(@PathVariable Long id, @RequestParam(defaultValue = "0") @Min(0) int page,
                            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return trails.media(id, page, size);
    }

    @PostMapping("/{id}/media")
    @ResponseStatus(HttpStatus.CREATED)
    MediaDto addMedia(@AuthenticationPrincipal AuthUser me, @PathVariable Long id, @RequestParam MultipartFile file,
                      @RequestParam(required = false) @Size(max = 200) String caption) {
        return trails.addMedia(me, id, file, caption);
    }

    @DeleteMapping("/{id}/media/{mediaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteMedia(@AuthenticationPrincipal AuthUser me, @PathVariable Long id, @PathVariable Long mediaId) {
        trails.deleteMedia(me, id, mediaId);
    }

    private static TrailService.Sort sort(String name) {
        try {
            return TrailService.Sort.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("INVALID_SORT", "sort must be one of name, length, rating, safety");
        }
    }
}
