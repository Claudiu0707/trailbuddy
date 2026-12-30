package ro.trailbuddy.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.trailbuddy.config.ApiException;
import ro.trailbuddy.dto.UserDtos.*;
import ro.trailbuddy.entity.User;
import ro.trailbuddy.repository.UserRepository;
import ro.trailbuddy.security.JwtService;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final JwtService jwt;
    private final SanctionService sanctions;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String username = request.username().toLowerCase(Locale.ROOT);
        String email = request.email().toLowerCase(Locale.ROOT);
        if (users.existsByUsername(username)) {
            throw ApiException.conflict("USERNAME_TAKEN", "This username is already taken");
        }
        if (users.existsByEmail(email)) {
            throw ApiException.conflict("EMAIL_TAKEN", "An account with this email already exists");
        }
        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPasswordHash(passwords.encode(request.password()));
        user.setDisplayName(request.displayName().trim());
        return respond(users.saveAndFlush(user));
    }

    /** Banned users can sign in so that they can read the reason and appeal; the status filter blocks the rest. */
    @Transactional
    public AuthResponse login(LoginRequest request) {
        String login = request.usernameOrEmail().trim().toLowerCase(Locale.ROOT);
        User user = users.findByUsernameOrEmail(login, login).orElse(null);
        // Hash even when the user is unknown so that response time does not reveal which accounts exist.
        boolean valid = user == null
                ? passwords.encode(request.password()) == null
                : passwords.matches(request.password(), user.getPasswordHash());
        if (!valid) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "Wrong username or password");
        }
        return respond(sanctions.isExpired(user) ? sanctions.recompute(user.getId()) : user);
    }

    private AuthResponse respond(User user) {
        JwtService.IssuedToken token = jwt.issue(user);
        return new AuthResponse(token.value(), token.expiresAt(), MeDto.of(user));
    }
}
