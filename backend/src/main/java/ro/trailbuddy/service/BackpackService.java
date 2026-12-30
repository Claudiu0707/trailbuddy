package ro.trailbuddy.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.trailbuddy.config.ApiException;
import ro.trailbuddy.dto.AdventureDtos.ItemDto;
import ro.trailbuddy.dto.AdventureDtos.ItemRequest;
import ro.trailbuddy.entity.*;
import ro.trailbuddy.repository.AdventureItemRepository;
import ro.trailbuddy.security.AuthUser;

import java.time.Clock;
import java.time.Duration;
import java.util.function.Consumer;

/**
 * Shared packing list. Three independent things can be true of an item:
 * <ul>
 * <li>locked: someone is editing it right now. Expires after two minutes unless renewed. Nobody else can change
 *     the item meanwhile, and renaming it or changing its quantity requires holding the lock;</li>
 * <li>claimed: someone promised to bring it. Only they (or the trip's creator) can tick it off;</li>
 * <li>checked: it is packed.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Transactional
public class BackpackService {
    static final Duration LOCK_TTL = Duration.ofMinutes(2);
    private static final int MAX_ITEMS = 300;

    private final AdventureItemRepository items;
    private final AdventureService adventures;
    private final UserService users;
    private final Clock clock;

    public ItemDto add(AuthUser me, Long adventureId, ItemRequest r) {
        Adventure a = adventures.accepted(me, adventureId).getAdventure();
        AdventureService.requireUpcoming(a);
        if (items.countByAdventureId(adventureId) >= MAX_ITEMS) {
            throw ApiException.conflict("BACKPACK_FULL", "The packing list cannot have more than " + MAX_ITEMS + " items");
        }
        return ItemDto.of(items.save(newItem(a, r)), clock.instant());
    }

    /** Takes the lock, or renews it when the caller already holds it. */
    public ItemDto lock(AuthUser me, Long id) {
        return change(me, id, i -> {
            i.setLockedBy(users.get(me.id()));
            i.setLockExpiresAt(clock.instant().plus(LOCK_TTL));
        });
    }

    /** Renews a lock that is still held; unlike {@link #lock} it never takes an expired one back. */
    public ItemDto heartbeat(AuthUser me, Long id) {
        return change(me, id, i -> {
            requireLock(me, i);
            i.setLockExpiresAt(clock.instant().plus(LOCK_TTL));
        });
    }

    public ItemDto unlock(AuthUser me, Long id) {
        return change(me, id, BackpackService::release);
    }

    public ItemDto edit(AuthUser me, Long id, ItemRequest r) {
        return change(me, id, i -> {
            requireLock(me, i);
            apply(i, r);
            release(i);
        });
    }

    public ItemDto claim(AuthUser me, Long id) {
        return change(me, id, i -> {
            if (i.getClaimedBy() != null && !i.getClaimedBy().getId().equals(me.id())) {
                throw ApiException.conflict("ALREADY_CLAIMED", i.getClaimedBy().getDisplayName() + " is bringing this");
            }
            i.setClaimedBy(users.get(me.id()));
        });
    }

    public ItemDto unclaim(AuthUser me, Long id) {
        return change(me, id, i -> {
            requireClaimantOrCreator(me, i);
            i.setClaimedBy(null);
        });
    }

    public ItemDto check(AuthUser me, Long id, boolean checked) {
        return change(me, id, i -> {
            requireClaimantOrCreator(me, i);
            i.setChecked(checked);
            i.setCheckedBy(checked ? users.get(me.id()) : null);
        });
    }

    public void delete(AuthUser me, Long id) {
        items.delete(editable(me, id));
    }

    static AdventureItem newItem(Adventure a, ItemRequest r) {
        AdventureItem i = new AdventureItem();
        i.setAdventure(a);
        apply(i, r);
        return i;
    }

    private static void apply(AdventureItem i, ItemRequest r) {
        i.setCategory(r.category().trim());
        i.setName(r.name().trim());
        i.setQuantity(r.quantity() == null ? 1 : r.quantity());
    }

    private static void release(AdventureItem i) {
        i.setLockedBy(null);
        i.setLockExpiresAt(null);
    }

    private ItemDto change(AuthUser me, Long id, Consumer<AdventureItem> change) {
        AdventureItem item = editable(me, id);
        change.accept(item);
        return ItemDto.of(item, clock.instant());
    }

    /** Loads the item under a row lock and checks membership, trip status and other people's edit locks. */
    private AdventureItem editable(AuthUser me, Long id) {
        AdventureItem i = items.findForUpdate(id).orElseThrow(() -> ApiException.notFound("Item"));
        adventures.accepted(me, i.getAdventure().getId());
        AdventureService.requireUpcoming(i.getAdventure());
        User holder = i.activeLockHolder(clock.instant());
        if (holder != null && !holder.getId().equals(me.id())) {
            throw ApiException.conflict("ITEM_LOCKED", holder.getDisplayName() + " is editing this item");
        }
        return i;
    }

    private void requireLock(AuthUser me, AdventureItem i) {
        User holder = i.activeLockHolder(clock.instant());
        if (holder == null || !holder.getId().equals(me.id())) {
            throw ApiException.conflict("LOCK_REQUIRED", "Your edit lock has expired. Open the item again.");
        }
    }

    private static void requireClaimantOrCreator(AuthUser me, AdventureItem i) {
        if (i.getClaimedBy() != null && !i.getClaimedBy().getId().equals(me.id())
                && !i.getAdventure().getCreator().getId().equals(me.id())) {
            throw ApiException.conflict("CLAIMED_BY_OTHER", i.getClaimedBy().getDisplayName() + " is bringing this");
        }
    }
}
