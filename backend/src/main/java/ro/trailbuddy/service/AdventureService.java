package ro.trailbuddy.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.trailbuddy.config.ApiException;
import ro.trailbuddy.dto.AdventureDtos.*;
import ro.trailbuddy.dto.UserDtos.UserSummary;
import ro.trailbuddy.entity.*;
import ro.trailbuddy.repository.*;
import ro.trailbuddy.security.AuthUser;

import java.time.Clock;
import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

/** Group trips: who is in, and the shared notes. The backpack lives in {@link BackpackService}. */
@Service
@RequiredArgsConstructor
@Transactional
public class AdventureService {
    /** A trip stays editable through its first day before the job archives it. */
    static final Duration ARCHIVE_AFTER = Duration.ofHours(24);

    private final AdventureRepository adventures;
    private final AdventureParticipationRepository participations;
    private final AdventureItemRepository items;
    private final UserBlockRepository blocks;
    private final UserService users;
    private final TrailService trails;
    private final RegionService regions;
    private final NotificationService notifications;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<AdventureSummary> mine(AuthUser me) {
        List<AdventureParticipation> found = participations.findMine(me.id(),
                List.of(ParticipationStatus.ACCEPTED, ParticipationStatus.PENDING));
        return summaries(found);
    }

    @Transactional(readOnly = true)
    public AdventureDetail detail(AuthUser me, Long id) {
        AdventureParticipation mine = participation(me, id);
        Adventure a = mine.getAdventure();
        boolean member = mine.getStatus() == ParticipationStatus.ACCEPTED;
        List<ParticipantDto> people = participations.findAllOf(id).stream()
                .filter(p -> p.getStatus() != ParticipationStatus.DENIED)
                .map(p -> new ParticipantDto(p.getId(), UserSummary.of(p.getUser()), p.getStatus())).toList();
        return new AdventureDetail(summaries(List.of(mine)).getFirst(), a.getDescription(),
                member ? a.getNotes() : null, member ? a.getNotesVersion() : null, a.getRepeatedFromId(), people,
                member ? items.findAllOf(id).stream().map(i -> ItemDto.of(i, clock.instant())).toList() : List.of());
    }

    public Long create(AuthUser me, AdventureRequest r) {
        Trail trail = r.trailId() == null ? null : trails.get(r.trailId());
        if (trail == null && r.regionId() == null) {
            throw ApiException.badRequest("REGION_REQUIRED", "Choose a trail or a region");
        }
        Adventure a = new Adventure();
        a.setCreator(users.get(me.id()));
        a.setTrail(trail);
        a.setRegion(trail != null ? trail.getRegion() : regions.get(r.regionId()));
        a.setTitle(r.title().trim());
        a.setDescription(r.description());
        a.setNotes(r.notes());
        a.setStartAt(r.startAt());
        adventures.save(a);
        join(a, a.getCreator(), null, ParticipationStatus.ACCEPTED);
        if (r.items() != null) {
            r.items().forEach(i -> items.save(BackpackService.newItem(a, i)));
        }
        return a.getId();
    }

    public void updateNotes(AuthUser me, Long id, NotesRequest r) {
        Adventure a = lockUpcoming(me, id);
        if (a.getNotesVersion() != r.version()) {
            throw ApiException.conflict("NOTES_CHANGED",
                    "Someone else changed the notes while you were editing. Reload to see their version.");
        }
        a.setNotes(r.notes());
        a.setNotesVersion(a.getNotesVersion() + 1);
    }

    /** Copies the plan and packing list to a new date; claims and ticks start fresh. */
    public Long repeat(AuthUser me, Long id, RepeatRequest r) {
        AdventureParticipation mine = accepted(me, id);
        Adventure source = mine.getAdventure();
        Adventure copy = new Adventure();
        copy.setCreator(mine.getUser());
        copy.setRegion(source.getRegion());
        copy.setTrail(source.getTrail());
        copy.setTitle(source.getTitle());
        copy.setDescription(source.getDescription());
        copy.setNotes(source.getNotes());
        copy.setStartAt(r.startAt());
        copy.setRepeatedFromId(source.getId());
        adventures.save(copy);
        join(copy, mine.getUser(), null, ParticipationStatus.ACCEPTED);
        for (AdventureItem i : items.findAllOf(id)) {
            items.save(BackpackService.newItem(copy, new ItemRequest(i.getCategory(), i.getName(), i.getQuantity())));
        }
        if (r.inviteParticipants()) {
            participations.findAllOf(id).stream()
                    .filter(p -> p.getStatus() == ParticipationStatus.ACCEPTED && !p.getUser().getId().equals(me.id()))
                    .filter(p -> !blocks.existsBetween(me.id(), p.getUser().getId()))
                    .forEach(p -> invite(copy, mine.getUser(), p.getUser(), null));
        }
        return copy.getId();
    }

    /** When the creator leaves, the longest-standing participant takes over; an empty trip is deleted. */
    public void leave(AuthUser me, Long id) {
        AdventureParticipation mine = accepted(me, id);
        Adventure a = adventures.findForUpdate(id).orElseThrow(() -> ApiException.notFound("Adventure"));
        User heir = participations.findAllOf(id).stream()
                .filter(p -> p.getStatus() == ParticipationStatus.ACCEPTED && !p.getUser().getId().equals(me.id()))
                .map(AdventureParticipation::getUser).findFirst().orElse(null);
        if (heir == null) {
            adventures.delete(a);
            return;
        }
        if (a.getCreator().getId().equals(me.id())) {
            a.setCreator(heir);
        }
        participations.delete(mine);
        items.releaseClaims(id, me.id());
        items.releaseLocks(id, me.id());
    }

    /** Any participant may invite, but not across a block with themselves or with the creator. */
    public void invite(AuthUser me, Long id, InviteRequest r) {
        Adventure a = lockUpcoming(me, id);
        User target = users.byUsername(r.username().trim());
        if (blocks.existsBetween(me.id(), target.getId())
                || blocks.existsBetween(a.getCreator().getId(), target.getId())) {
            throw ApiException.notFound("User");
        }
        AdventureParticipation existing = participations.findByAdventureIdAndUserId(id, target.getId()).orElse(null);
        if (existing != null && existing.getStatus() != ParticipationStatus.DENIED) {
            throw ApiException.conflict("ALREADY_INVITED", existing.getStatus() == ParticipationStatus.ACCEPTED
                    ? "This person already takes part" : "This person is already invited");
        }
        invite(a, users.get(me.id()), target, existing);
    }

    public void accept(AuthUser me, Long participationId) {
        AdventureParticipation p = pending(me, participationId);
        Adventure a = p.getAdventure();
        requireUpcoming(a);
        p.setStatus(ParticipationStatus.ACCEPTED);
        p.setRespondedAt(clock.instant());
        User inviter = p.getInvitedBy() == null ? a.getCreator() : p.getInvitedBy();
        notifications.notify(inviter, NotificationType.PARTICIPATION_ACCEPTED, p.getUser(),
                "%s joined \"%s\"".formatted(p.getUser().getDisplayName(), a.getTitle()), "ADVENTURE", a.getId());
    }

    public void deny(AuthUser me, Long participationId) {
        AdventureParticipation p = pending(me, participationId);
        p.setStatus(ParticipationStatus.DENIED);
        p.setRespondedAt(clock.instant());
    }

    public int archivePast() {
        return adventures.archiveStartedBefore(clock.instant().minus(ARCHIVE_AFTER));
    }

    /** Accepted participation of the caller; outsiders get the same answer as for a missing adventure. */
    AdventureParticipation accepted(AuthUser me, Long adventureId) {
        AdventureParticipation p = participation(me, adventureId);
        if (p.getStatus() != ParticipationStatus.ACCEPTED) {
            throw ApiException.forbidden("Accept the invitation first");
        }
        return p;
    }

    static void requireUpcoming(Adventure a) {
        if (a.getStatus() != AdventureStatus.UPCOMING) {
            throw ApiException.conflict("ADVENTURE_ARCHIVED", "This adventure is archived. Repeat it to plan it again.");
        }
    }

    private Adventure lockUpcoming(AuthUser me, Long id) {
        Adventure a = adventures.findForUpdate(id).orElseThrow(() -> ApiException.notFound("Adventure"));
        accepted(me, id);
        requireUpcoming(a);
        return a;
    }

    private AdventureParticipation participation(AuthUser me, Long adventureId) {
        return participations.findByAdventureIdAndUserId(adventureId, me.id())
                .filter(p -> p.getStatus() != ParticipationStatus.DENIED)
                .orElseThrow(() -> ApiException.notFound("Adventure"));
    }

    private AdventureParticipation pending(AuthUser me, Long participationId) {
        return participations.findById(participationId)
                .filter(p -> p.getUser().getId().equals(me.id()) && p.getStatus() == ParticipationStatus.PENDING)
                .orElseThrow(() -> ApiException.notFound("Invitation"));
    }

    private void invite(Adventure a, User inviter, User target, AdventureParticipation denied) {
        if (denied == null) {
            join(a, target, inviter, ParticipationStatus.PENDING);
        } else {
            denied.setStatus(ParticipationStatus.PENDING);
            denied.setInvitedBy(inviter);
            denied.setRespondedAt(null);
        }
        notifications.notify(target, NotificationType.ADVENTURE_INVITE, inviter,
                "%s invited you to \"%s\"".formatted(inviter.getDisplayName(), a.getTitle()), "ADVENTURE", a.getId());
    }

    private void join(Adventure a, User user, User invitedBy, ParticipationStatus status) {
        AdventureParticipation p = new AdventureParticipation();
        p.setAdventure(a);
        p.setUser(user);
        p.setInvitedBy(invitedBy);
        p.setStatus(status);
        participations.save(p);
    }

    private List<AdventureSummary> summaries(List<AdventureParticipation> mine) {
        if (mine.isEmpty()) {
            return List.of();
        }
        List<Long> ids = mine.stream().map(p -> p.getAdventure().getId()).toList();
        Map<Long, Long> people = counts(participations.countAccepted(ids));
        Map<Long, Long> total = counts(items.countByAdventure(ids));
        Map<Long, Long> checked = counts(items.countCheckedByAdventure(ids));
        return mine.stream().map(p -> {
            Adventure a = p.getAdventure();
            Trail t = a.getTrail();
            return new AdventureSummary(a.getId(), a.getTitle(), a.getRegion().getId(), a.getRegion().getName(),
                    t == null ? null : t.getId(), t == null ? null : t.getName(), UserSummary.of(a.getCreator()),
                    a.getStartAt(), a.getStatus(), p.getStatus(), p.getId(), people.getOrDefault(a.getId(), 0L),
                    total.getOrDefault(a.getId(), 0L), checked.getOrDefault(a.getId(), 0L));
        }).toList();
    }

    private static Map<Long, Long> counts(List<CountById> rows) {
        return rows.stream().collect(Collectors.toMap(CountById::getId, CountById::getTotal));
    }
}
