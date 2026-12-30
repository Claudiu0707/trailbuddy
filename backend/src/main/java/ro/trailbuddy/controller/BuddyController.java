package ro.trailbuddy.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ro.trailbuddy.dto.UserDtos.*;
import ro.trailbuddy.security.AuthUser;
import ro.trailbuddy.service.BuddyService;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
class BuddyController {
    private final BuddyService buddies;

    @GetMapping("/buddies")
    BuddiesDto overview(@AuthenticationPrincipal AuthUser me) {
        return buddies.overview(me);
    }

    @PostMapping("/buddies/requests/{username}")
    @ResponseStatus(HttpStatus.CREATED)
    ProfileDto request(@AuthenticationPrincipal AuthUser me, @PathVariable String username) {
        return buddies.request(me, username);
    }

    @PostMapping("/buddies/requests/{id}/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void accept(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        buddies.accept(me, id);
    }

    @PostMapping("/buddies/requests/{id}/deny")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deny(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        buddies.deny(me, id);
    }

    @PostMapping("/buddies/requests/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        buddies.cancel(me, id);
    }

    @DeleteMapping("/buddies/{username}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@AuthenticationPrincipal AuthUser me, @PathVariable String username) {
        buddies.remove(me, username);
    }

    @PostMapping("/blocks/{username}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void block(@AuthenticationPrincipal AuthUser me, @PathVariable String username) {
        buddies.block(me, username);
    }

    @DeleteMapping("/blocks/{username}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unblock(@AuthenticationPrincipal AuthUser me, @PathVariable String username) {
        buddies.unblock(me, username);
    }
}
