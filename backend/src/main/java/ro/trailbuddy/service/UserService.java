package ro.trailbuddy.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.trailbuddy.config.ApiException;
import ro.trailbuddy.dto.UserDtos.*;
import ro.trailbuddy.entity.BuddyConnection;
import ro.trailbuddy.entity.BuddyStatus;
import ro.trailbuddy.entity.User;
import ro.trailbuddy.repository.*;
import ro.trailbuddy.security.AuthUser;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class UserService {
    private final UserRepository users;
    private final BuddyConnectionRepository connections;
    private final UserBlockRepository blocks;

    @Transactional(readOnly = true)
    public MeDto me(AuthUser me) {
        return MeDto.of(get(me.id()));
    }

    public MeDto update(AuthUser me, UpdateProfileRequest request) {
        User user = get(me.id());
        user.setDisplayName(request.displayName().trim());
        user.setBio(request.bio());
        user.setHomeLocation(request.homeLocation());
        user.setAvatarUrl(request.avatarUrl());
        return MeDto.of(user);
    }

    @Transactional(readOnly = true)
    public List<ProfileDto> search(AuthUser me, String query) {
        String term = query.trim().toLowerCase(Locale.ROOT);
        if (term.startsWith("@")) {
            term = term.substring(1);
        }
        if (term.isEmpty()) {
            return List.of();
        }
        List<User> found = users.search(SearchText.pattern(term), me.id(), PageRequest.of(0, 20));
        if (found.isEmpty()) {
            return List.of();
        }
        Map<Long, BuddyConnection> byUser = connections
                .findBetween(me.id(), found.stream().map(User::getId).toList()).stream()
                .collect(Collectors.toMap(c -> c.other(me.id()).getId(), c -> c));
        return found.stream().map(u -> profile(me, u, byUser.get(u.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public ProfileDto profile(AuthUser me, String username) {
        User user = byUsername(username);
        if (!me.isModerator() && blocks.existsBetween(me.id(), user.getId())) {
            throw ApiException.notFound("User");
        }
        return profile(me, user, connections.findBetween(me.id(), user.getId()).orElse(null));
    }

    User get(Long id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("User"));
    }

    User byUsername(String username) {
        String name = username.startsWith("@") ? username.substring(1) : username;
        return users.findByUsername(name.toLowerCase(Locale.ROOT)).orElseThrow(() -> ApiException.notFound("User"));
    }

    private static ProfileDto profile(AuthUser me, User user, BuddyConnection connection) {
        Relation relation = Relation.NONE;
        Long requestId = null;
        if (user.getId().equals(me.id())) {
            relation = Relation.SELF;
        } else if (connection != null && connection.getStatus() == BuddyStatus.ACCEPTED) {
            relation = Relation.BUDDIES;
        } else if (connection != null && connection.getStatus() == BuddyStatus.PENDING) {
            relation = connection.getRequester().getId().equals(me.id())
                    ? Relation.REQUEST_SENT : Relation.REQUEST_RECEIVED;
            requestId = connection.getId();
        }
        return new ProfileDto(UserSummary.of(user), user.getBio(), user.getHomeLocation(), user.getCreatedAt(),
                relation, requestId, me.isModerator() ? user.getRole() : null,
                me.isModerator() ? user.getAccountStatus() : null);
    }
}
