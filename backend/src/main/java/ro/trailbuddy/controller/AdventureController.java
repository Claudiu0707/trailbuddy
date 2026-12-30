package ro.trailbuddy.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ro.trailbuddy.dto.AdventureDtos.*;
import ro.trailbuddy.security.AuthUser;
import ro.trailbuddy.service.AdventureService;
import ro.trailbuddy.service.BackpackService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/adventures")
@RequiredArgsConstructor
class AdventureController {
    private final AdventureService adventures;
    private final BackpackService backpack;

    @GetMapping
    List<AdventureSummary> mine(@AuthenticationPrincipal AuthUser me) {
        return adventures.mine(me);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    AdventureDetail create(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody AdventureRequest request) {
        return adventures.detail(me, adventures.create(me, request));
    }

    @GetMapping("/{id}")
    AdventureDetail detail(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return adventures.detail(me, id);
    }

    @PatchMapping("/{id}/notes")
    AdventureDetail notes(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                          @Valid @RequestBody NotesRequest request) {
        adventures.updateNotes(me, id, request);
        return adventures.detail(me, id);
    }

    @PostMapping("/{id}/repeat")
    @ResponseStatus(HttpStatus.CREATED)
    AdventureDetail repeat(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                           @Valid @RequestBody RepeatRequest request) {
        return adventures.detail(me, adventures.repeat(me, id, request));
    }

    @PostMapping("/{id}/leave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void leave(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        adventures.leave(me, id);
    }

    @PostMapping("/{id}/invites")
    @ResponseStatus(HttpStatus.CREATED)
    AdventureDetail invite(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                           @Valid @RequestBody InviteRequest request) {
        adventures.invite(me, id, request);
        return adventures.detail(me, id);
    }

    @PostMapping("/participations/{id}/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void accept(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        adventures.accept(me, id);
    }

    @PostMapping("/participations/{id}/deny")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deny(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        adventures.deny(me, id);
    }

    @PostMapping("/{id}/items")
    @ResponseStatus(HttpStatus.CREATED)
    ItemDto addItem(@AuthenticationPrincipal AuthUser me, @PathVariable Long id, @Valid @RequestBody ItemRequest request) {
        return backpack.add(me, id, request);
    }

    @PatchMapping("/items/{id}")
    ItemDto edit(@AuthenticationPrincipal AuthUser me, @PathVariable Long id, @Valid @RequestBody ItemRequest request) {
        return backpack.edit(me, id, request);
    }

    @PostMapping("/items/{id}/lock")
    ItemDto lock(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return backpack.lock(me, id);
    }

    @PostMapping("/items/{id}/heartbeat")
    ItemDto heartbeat(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return backpack.heartbeat(me, id);
    }

    @PostMapping("/items/{id}/unlock")
    ItemDto unlock(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return backpack.unlock(me, id);
    }

    @PostMapping("/items/{id}/claim")
    ItemDto claim(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return backpack.claim(me, id);
    }

    @PostMapping("/items/{id}/unclaim")
    ItemDto unclaim(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return backpack.unclaim(me, id);
    }

    @PostMapping("/items/{id}/check")
    ItemDto check(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return backpack.check(me, id, true);
    }

    @PostMapping("/items/{id}/uncheck")
    ItemDto uncheck(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return backpack.check(me, id, false);
    }

    @DeleteMapping("/items/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        backpack.delete(me, id);
    }
}
