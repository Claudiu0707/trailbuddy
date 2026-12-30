package ro.trailbuddy.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.trailbuddy.config.ApiException;
import ro.trailbuddy.dto.ModerationDtos.*;
import ro.trailbuddy.dto.PageDto;
import ro.trailbuddy.entity.*;
import ro.trailbuddy.repository.*;
import ro.trailbuddy.security.AuthUser;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class ModerationService {
    private final ModerationActionRepository actions;
    private final ModerationConfigRepository configs;
    private final AppealRepository appeals;
    private final PostRepository posts;
    private final UserService users;
    private final SanctionService sanctions;
    private final NotificationService notifications;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageDto<ActionDto> history(int page, int size) {
        Page<ModerationAction> found = actions.findAllByOrderByCreatedAtDescIdDesc(PageRequest.of(page, size));
        return PageDto.of(found, withAppeals(found.getContent(), true));
    }

    public void removePost(AuthUser me, Long postId, String reason) {
        AbstractPost post = posts.findByIdAndDeletedAtIsNull(postId).orElseThrow(() -> ApiException.notFound("Post"));
        requireOutranks(me, post.getAuthor());
        post.setDeletedAt(clock.instant());
        ModerationAction action = record(me, post.getAuthor(), ModerationActionType.REMOVE_POST, reason, null);
        action.setPost(post);
        tell(action, "One of your posts was removed by a moderator. Reason: " + reason);
    }

    public void restrict(AuthUser me, Long userId, TimedSanctionRequest r) {
        Instant until = until(r.days(), config().getMaxRestrictionDays(), "restriction");
        sanction(me, userId, ModerationActionType.RESTRICT, r.reason(), until,
                "Your account is restricted to read-only access for " + days(r.days()));
    }

    public void tempBan(AuthUser me, Long userId, TimedSanctionRequest r) {
        Instant until = until(r.days(), config().getMaxBanDays(), "ban");
        sanction(me, userId, ModerationActionType.TEMP_BAN, r.reason(), until,
                "Your account is banned for " + days(r.days()));
    }

    public void permBan(AuthUser me, Long userId, String reason) {
        sanction(me, userId, ModerationActionType.PERM_BAN, reason, null, "Your account is permanently banned");
    }

    /** What was done to the caller's account and posts, with the state of any appeal. */
    @Transactional(readOnly = true)
    public List<ActionDto> mine(AuthUser me) {
        return withAppeals(actions.findTop50ByTargetUserIdOrderByCreatedAtDescIdDesc(me.id()), false);
    }

    public ActionDto appeal(AuthUser me, AppealRequest r) {
        ModerationAction action = actions.findById(r.actionId())
                .filter(a -> a.getTargetUser().getId().equals(me.id()))
                .orElseThrow(() -> ApiException.notFound("Moderation decision"));
        if (appeals.existsByActionId(action.getId())) {
            throw ApiException.conflict("ALREADY_APPEALED", "This decision was already appealed");
        }
        if (action.getRevokedAt() != null) {
            throw ApiException.conflict("ALREADY_REVOKED", "This decision was already reversed");
        }
        Appeal appeal = new Appeal();
        appeal.setAction(action);
        appeal.setMessage(r.message().trim());
        appeal.setCreatedAt(clock.instant());
        return ActionDto.of(action, appeals.save(appeal), false);
    }

    @Transactional(readOnly = true)
    public List<ActionDto> appeals(AppealStatus status) {
        return appeals.findTop200ByStatusOrderByCreatedAt(status).stream()
                .map(a -> ActionDto.of(a.getAction(), a, true)).toList();
    }

    /** Overturning undoes the decision: the post comes back, or the account status is worked out again without it. */
    public ActionDto resolve(AuthUser me, Long appealId, ResolveAppealRequest r) {
        Appeal appeal = appeals.findForUpdate(appealId).orElseThrow(() -> ApiException.notFound("Appeal"));
        if (appeal.getStatus() != AppealStatus.PENDING) {
            throw ApiException.conflict("ALREADY_RESOLVED", "This appeal was already decided");
        }
        ModerationAction action = appeal.getAction();
        appeal.setStatus(r.overturn() ? AppealStatus.OVERTURNED : AppealStatus.UPHELD);
        appeal.setResolutionNote(r.note());
        appeal.setResolvedBy(users.get(me.id()));
        appeal.setResolvedAt(clock.instant());
        if (r.overturn()) {
            action.setRevokedAt(clock.instant());
            if (action.getType() == ModerationActionType.REMOVE_POST) {
                if (action.getPost() != null) {
                    action.getPost().setDeletedAt(null);
                }
            } else {
                sanctions.recompute(action.getTargetUser().getId());
            }
        }
        tell(action, (r.overturn() ? "Your appeal was accepted and the decision was reversed."
                : "Your appeal was reviewed and the decision stands.")
                + (r.note() == null || r.note().isBlank() ? "" : " " + r.note()));
        return ActionDto.of(action, appeal, true);
    }

    public void changeRole(AuthUser me, Long userId, Role role) {
        if (userId.equals(me.id())) {
            // Also guarantees that at least one administrator always remains.
            throw ApiException.conflict("OWN_ROLE", "You cannot change your own role");
        }
        User user = users.get(userId);
        if (user.getRole() != role) {
            user.setRole(role);
            notifications.notify(user, NotificationType.MODERATION_UPDATE, null,
                    "Your role is now " + role.name().toLowerCase(Locale.ROOT), "USER", userId);
        }
    }

    @Transactional(readOnly = true)
    public ConfigDto getConfig() {
        return dto(config());
    }

    public ConfigDto updateConfig(ConfigDto r) {
        ModerationConfig config = config();
        config.setMaxRestrictionDays(r.maxRestrictionDays());
        config.setMaxBanDays(r.maxBanDays());
        return dto(config);
    }

    private void sanction(AuthUser me, Long userId, ModerationActionType type, String reason, Instant until, String what) {
        User target = users.get(userId);
        requireOutranks(me, target);
        ModerationAction action = record(me, target, type, reason, until);
        actions.flush();
        sanctions.recompute(userId);
        tell(action, what + ". Reason: " + reason);
    }

    private ModerationAction record(AuthUser me, User target, ModerationActionType type, String reason, Instant until) {
        ModerationAction action = new ModerationAction();
        action.setType(type);
        action.setModerator(users.get(me.id()));
        action.setTargetUser(target);
        action.setReason(reason);
        action.setExpiresAt(until);
        action.setCreatedAt(clock.instant());
        return actions.save(action);
    }

    private void tell(ModerationAction action, String message) {
        notifications.notify(action.getTargetUser(), NotificationType.MODERATION_UPDATE, null, message,
                "MODERATION_ACTION", action.getId());
    }

    /** Staff may only act on people below them, which also rules out acting on oneself. */
    private static void requireOutranks(AuthUser me, User target) {
        if (me.role().compareTo(target.getRole()) <= 0) {
            throw ApiException.forbidden("You can only moderate users with a lower role than yours");
        }
    }

    private Instant until(int days, int max, String what) {
        if (days > max) {
            throw ApiException.badRequest("DURATION_TOO_LONG", "The longest allowed " + what + " is " + days(max));
        }
        return clock.instant().plus(Duration.ofDays(days));
    }

    private static String days(int n) {
        return n + (n == 1 ? " day" : " days");
    }

    private ModerationConfig config() {
        return configs.findById(ModerationConfig.ID).orElseThrow();
    }

    private static ConfigDto dto(ModerationConfig c) {
        return new ConfigDto(c.getMaxRestrictionDays(), c.getMaxBanDays());
    }

    private List<ActionDto> withAppeals(List<ModerationAction> page, boolean forStaff) {
        Map<Long, Appeal> byAction = appeals.findByActionIdIn(page.stream().map(ModerationAction::getId).toList())
                .stream().collect(Collectors.toMap(a -> a.getAction().getId(), a -> a));
        return page.stream().map(a -> ActionDto.of(a, byAction.get(a.getId()), forStaff)).toList();
    }
}
