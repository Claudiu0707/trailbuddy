package ro.trailbuddy.entity;

/** Ordered from least to most privileged; unauthenticated callers have no role (guest). */
public enum Role {
    REGULAR, MODERATOR, ADMINISTRATOR;

    public boolean atLeast(Role other) {
        return compareTo(other) >= 0;
    }
}
