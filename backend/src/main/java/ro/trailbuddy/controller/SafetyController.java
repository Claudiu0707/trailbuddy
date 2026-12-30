package ro.trailbuddy.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ro.trailbuddy.dto.SafetyDtos.*;
import ro.trailbuddy.entity.HazardVoteKind;
import ro.trailbuddy.security.AuthUser;
import ro.trailbuddy.service.SafetyService;
import ro.trailbuddy.service.SafetyService.Area;

import java.util.List;

@RestController
@RequestMapping("/api/v1/safety")
@RequiredArgsConstructor
class SafetyController {
    private final SafetyService safety;

    @GetMapping("/hazards")
    List<HazardDto> hazards(@RequestParam(required = false) @Min(-90) @Max(90) Double lat,
                            @RequestParam(required = false) @Min(-180) @Max(180) Double lng,
                            @RequestParam(required = false) @Positive @Max(200) Double radiusKm,
                            @RequestParam(required = false) Long trailId) {
        return safety.hazards(new Area(lat, lng, radiusKm), trailId);
    }

    @PostMapping("/hazards")
    @ResponseStatus(HttpStatus.CREATED)
    HazardDto report(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody HazardRequest request) {
        return safety.reportHazard(me, request);
    }

    @PostMapping("/hazards/{id}/confirm")
    HazardDto confirm(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return safety.vote(me, id, HazardVoteKind.CONFIRM);
    }

    @PostMapping("/hazards/{id}/bump")
    HazardDto bump(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return safety.vote(me, id, HazardVoteKind.BUMP);
    }

    @PostMapping("/hazards/{id}/not-seen")
    HazardDto notSeen(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return safety.vote(me, id, HazardVoteKind.NOT_SEEN);
    }

    @PostMapping("/hazards/{id}/resolve")
    HazardDto resolve(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return safety.resolve(me, id);
    }

    @DeleteMapping("/hazards/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteHazard(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        safety.deleteHazard(me, id);
    }

    @GetMapping("/wildlife")
    List<WildlifeDto> wildlife(@RequestParam(required = false) @Min(-90) @Max(90) Double lat,
                               @RequestParam(required = false) @Min(-180) @Max(180) Double lng,
                               @RequestParam(required = false) @Positive @Max(200) Double radiusKm,
                               @RequestParam(required = false) Long trailId) {
        return safety.wildlife(new Area(lat, lng, radiusKm), trailId);
    }

    @PostMapping("/wildlife")
    @ResponseStatus(HttpStatus.CREATED)
    WildlifeDto reportWildlife(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody WildlifeRequest request) {
        return safety.reportWildlife(me, request);
    }

    @PostMapping("/wildlife/{id}/confirm")
    WildlifeDto confirmWildlife(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return safety.confirmWildlife(me, id);
    }

    @DeleteMapping("/wildlife/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteWildlife(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        safety.deleteWildlife(me, id);
    }
}
