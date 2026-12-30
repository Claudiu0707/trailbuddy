package ro.trailbuddy.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ro.trailbuddy.dto.ModerationDtos.*;
import ro.trailbuddy.dto.PageDto;
import ro.trailbuddy.entity.AppealStatus;
import ro.trailbuddy.security.AuthUser;
import ro.trailbuddy.service.HealthService;
import ro.trailbuddy.service.ModerationService;

import java.util.List;

/** /moderation needs MODERATOR and /admin needs ADMINISTRATOR (see SecurityConfig); appeals are open to any account. */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
class ModerationController {
    private final ModerationService moderation;
    private final HealthService health;

    @GetMapping("/moderation/actions")
    PageDto<ActionDto> history(@RequestParam(defaultValue = "0") @Min(0) int page,
                               @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return moderation.history(page, size);
    }

    @PostMapping("/moderation/posts/{id}/remove")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removePost(@AuthenticationPrincipal AuthUser me, @PathVariable Long id, @Valid @RequestBody ReasonRequest request) {
        moderation.removePost(me, id, request.reason());
    }

    @PostMapping("/moderation/users/{id}/restrict")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void restrict(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                  @Valid @RequestBody TimedSanctionRequest request) {
        moderation.restrict(me, id, request);
    }

    @PostMapping("/moderation/users/{id}/temp-ban")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void tempBan(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                 @Valid @RequestBody TimedSanctionRequest request) {
        moderation.tempBan(me, id, request);
    }

    @PostMapping("/moderation/users/{id}/perm-ban")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void permBan(@AuthenticationPrincipal AuthUser me, @PathVariable Long id, @Valid @RequestBody ReasonRequest request) {
        moderation.permBan(me, id, request.reason());
    }

    @GetMapping("/appeals")
    List<ActionDto> myActions(@AuthenticationPrincipal AuthUser me) {
        return moderation.mine(me);
    }

    @PostMapping("/appeals")
    @ResponseStatus(HttpStatus.CREATED)
    ActionDto appeal(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody AppealRequest request) {
        return moderation.appeal(me, request);
    }

    @GetMapping("/admin/appeals")
    List<ActionDto> appeals(@RequestParam(defaultValue = "PENDING") AppealStatus status) {
        return moderation.appeals(status);
    }

    @PostMapping("/admin/appeals/{id}/resolve")
    ActionDto resolve(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                      @Valid @RequestBody ResolveAppealRequest request) {
        return moderation.resolve(me, id, request);
    }

    @PatchMapping("/admin/users/{id}/role")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void role(@AuthenticationPrincipal AuthUser me, @PathVariable Long id, @Valid @RequestBody RoleRequest request) {
        moderation.changeRole(me, id, request.role());
    }

    @GetMapping("/admin/config")
    ConfigDto config() {
        return moderation.getConfig();
    }

    @PutMapping("/admin/config")
    ConfigDto updateConfig(@Valid @RequestBody ConfigDto request) {
        return moderation.updateConfig(request);
    }

    @GetMapping("/admin/health")
    HealthDto health() {
        return health.health();
    }
}
