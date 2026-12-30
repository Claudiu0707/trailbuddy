package ro.trailbuddy.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.trailbuddy.config.ApiException;
import ro.trailbuddy.dto.UserDtos.*;
import ro.trailbuddy.entity.*;
import ro.trailbuddy.repository.*;
import ro.trailbuddy.security.AuthUser;

import java.time.Clock;
import java.util.List;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
@Transactional
public class BuddyService {
    private final BuddyConnectionRepository connections;
    private final UserBlockRepository blocks;
    private final UserService users;
    private final NotificationService notifications;
    private final Clock clock;

    @Transactional(readOnly = true)
    public BuddiesDto overview(AuthUser me) {
        List<BuddyConnection> pending = connections.findAllOf(me.id(), BuddyStatus.PENDING);
        return new BuddiesDto(
                connections.findAllOf(me.id(), BuddyStatus.ACCEPTED).stream()
                        .map(c -> UserSummary.of(c.other(me.id()))).toList(),
                requests(pending, me, BuddyConnection::getAddressee),
                requests(pending, me, BuddyConnection::getRequester),
                blocks.findAllByBlocker(me.id()).stream().map(b -> UserSummary.of(b.getBlocked())).toList());
    }

    private static List<BuddyRequestDto> requests(List<BuddyConnection> pending, AuthUser me,
                                                  Function<BuddyConnection, User> mySide) {
        return pending.stream().filter(c -> mySide.apply(c).getId().equals(me.id()))
                .map(c -> new BuddyRequestDto(c.getId(), UserSummary.of(c.other(me.id())), c.getCreatedAt())).toList();
    }

    /** Requesting someone who already requested you accepts their request. */
    public ProfileDto request(AuthUser me, String username) {
        User target = users.byUsername(username);
        if (target.getId().equals(me.id())) {
            throw ApiException.badRequest("SELF_REQUEST", "You cannot add yourself as a buddy");
        }
        if (blocks.existsBetween(me.id(), target.getId())) {
            // Same answer as for an unknown user, so that a block is not revealed.
            throw ApiException.notFound("User");
        }
        BuddyConnection connection = connections.findBetween(me.id(), target.getId()).orElse(null);
        if (connection != null && connection.getStatus() == BuddyStatus.ACCEPTED) {
            throw ApiException.conflict("ALREADY_BUDDIES", "You are already trail buddies");
        }
        if (connection != null && connection.getStatus() == BuddyStatus.PENDING) {
            if (connection.getRequester().getId().equals(me.id())) {
                throw ApiException.conflict("ALREADY_REQUESTED", "You already sent a request");
            }
            accept(connection);
            return users.profile(me, target.getUsername());
        }
        if (connection == null) {
            connection = new BuddyConnection();
        }
        connection.setRequester(users.get(me.id()));
        connection.setAddressee(target);
        connection.setStatus(BuddyStatus.PENDING);
        connection.setCreatedAt(clock.instant());
        connection.setRespondedAt(null);
        connections.saveAndFlush(connection);
        notifications.notify(target, NotificationType.FOLLOW_REQUEST, connection.getRequester(),
                connection.getRequester().getDisplayName() + " wants to be your trail buddy",
                "BUDDY_REQUEST", connection.getId());
        return users.profile(me, target.getUsername());
    }

    public void accept(AuthUser me, Long id) {
        accept(pendingFor(id, me, BuddyConnection::getAddressee));
    }

    public void deny(AuthUser me, Long id) {
        BuddyConnection connection = pendingFor(id, me, BuddyConnection::getAddressee);
        connection.setStatus(BuddyStatus.DENIED);
        connection.setRespondedAt(clock.instant());
    }

    public void cancel(AuthUser me, Long id) {
        connections.delete(pendingFor(id, me, BuddyConnection::getRequester));
    }

    public void remove(AuthUser me, String username) {
        BuddyConnection connection = connections.findBetween(me.id(), users.byUsername(username).getId())
                .filter(c -> c.getStatus() == BuddyStatus.ACCEPTED)
                .orElseThrow(() -> ApiException.notFound("Trail buddy"));
        connections.delete(connection);
    }

    public void block(AuthUser me, String username) {
        User target = users.byUsername(username);
        if (target.getId().equals(me.id())) {
            throw ApiException.badRequest("SELF_BLOCK", "You cannot block yourself");
        }
        connections.findBetween(me.id(), target.getId()).ifPresent(connections::delete);
        if (blocks.findByBlockerIdAndBlockedId(me.id(), target.getId()).isEmpty()) {
            UserBlock block = new UserBlock();
            block.setBlocker(users.get(me.id()));
            block.setBlocked(target);
            blocks.save(block);
        }
    }

    public void unblock(AuthUser me, String username) {
        blocks.findByBlockerIdAndBlockedId(me.id(), users.byUsername(username).getId()).ifPresent(blocks::delete);
    }

    private void accept(BuddyConnection connection) {
        connection.setStatus(BuddyStatus.ACCEPTED);
        connection.setRespondedAt(clock.instant());
        notifications.notify(connection.getRequester(), NotificationType.FOLLOW_ACCEPTED, connection.getAddressee(),
                connection.getAddressee().getDisplayName() + " accepted your buddy request",
                "USER", connection.getAddressee().getId());
    }

    private BuddyConnection pendingFor(Long id, AuthUser me, Function<BuddyConnection, User> owner) {
        return connections.findById(id)
                .filter(c -> c.getStatus() == BuddyStatus.PENDING && owner.apply(c).getId().equals(me.id()))
                .orElseThrow(() -> ApiException.notFound("Buddy request"));
    }
}
