package ro.trailbuddy.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ro.trailbuddy.dto.UserDtos.*;
import ro.trailbuddy.security.AuthUser;
import ro.trailbuddy.service.UserService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
class UserController {
    private final UserService users;

    @GetMapping("/me")
    MeDto me(@AuthenticationPrincipal AuthUser me) {
        return users.me(me);
    }

    @PutMapping("/me")
    MeDto update(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody UpdateProfileRequest request) {
        return users.update(me, request);
    }

    @GetMapping("/search")
    List<ProfileDto> search(@AuthenticationPrincipal AuthUser me, @RequestParam("q") @Size(max = 80) String query) {
        return users.search(me, query);
    }

    @GetMapping("/{username}")
    ProfileDto profile(@AuthenticationPrincipal AuthUser me, @PathVariable String username) {
        return users.profile(me, username);
    }
}
