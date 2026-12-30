package ro.trailbuddy.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.trailbuddy.config.ApiException;
import ro.trailbuddy.entity.*;
import ro.trailbuddy.repository.ModerationActionRepository;
import ro.trailbuddy.repository.UserRepository;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/**
 * Derives a user's account status from the moderation history. The columns on the user are only a cache of
 * "the most severe sanction in force", so overturning or outliving one sanction uncovers any other still running.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class SanctionService {
    private final UserRepository users;
    private final ModerationActionRepository actions;
    private final Clock clock;

    public boolean isExpired(User user) {
        Instant until = switch (user.getAccountStatus()) {
            case RESTRICTED -> user.getRestrictionUntil();
            case TEMP_BANNED -> user.getBanUntil();
            case ACTIVE, BANNED -> null;
        };
        return until != null && !until.isAfter(clock.instant());
    }

    public User recompute(Long userId) {
        User user = users.findForUpdate(userId).orElseThrow(() -> ApiException.notFound("User"));
        List<ModerationAction> inForce = actions.findInForce(userId, clock.instant());
        ModerationAction worst = inForce.stream().max(Comparator.comparing(ModerationAction::getType)
                .thenComparing(ModerationAction::getExpiresAt, Comparator.nullsLast(Comparator.naturalOrder())))
                .orElse(null);
        user.setAccountStatus(worst == null ? AccountStatus.ACTIVE : switch (worst.getType()) {
            case RESTRICT -> AccountStatus.RESTRICTED;
            case TEMP_BAN -> AccountStatus.TEMP_BANNED;
            case PERM_BAN -> AccountStatus.BANNED;
            case REMOVE_POST -> AccountStatus.ACTIVE;
        });
        user.setRestrictionUntil(latest(inForce, ModerationActionType.RESTRICT));
        user.setBanUntil(latest(inForce, ModerationActionType.TEMP_BAN));
        user.setBanReason(worst == null ? null : worst.getReason());
        return user;
    }

    public int liftExpired() {
        List<Long> expired = users.findIdsWithExpiredSanction(clock.instant());
        expired.forEach(this::recompute);
        return expired.size();
    }

    private static Instant latest(List<ModerationAction> inForce, ModerationActionType type) {
        return inForce.stream().filter(a -> a.getType() == type).map(ModerationAction::getExpiresAt)
                .max(Comparator.naturalOrder()).orElse(null);
    }
}
