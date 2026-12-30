package ro.trailbuddy.security;

import ro.trailbuddy.entity.AccountStatus;
import ro.trailbuddy.entity.Role;

/** Principal rebuilt from the database on every request, so role and status changes apply immediately. */
public record AuthUser(Long id, String username, Role role, AccountStatus status) {
    public boolean isModerator() {
        return role.atLeast(Role.MODERATOR);
    }

    /** Viewer id for visibility queries; guests get an id that matches no row. */
    public static Long idOrGuest(AuthUser user) {
        return user == null ? -1L : user.id();
    }
}
