package ro.trailbuddy.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import ro.trailbuddy.dto.UserDtos.UserSummary;
import ro.trailbuddy.entity.*;

import java.time.Instant;
import java.util.List;

public final class AdventureDtos {
    private AdventureDtos() {}

    /** Give a trail, or only a region for a trip without a fixed route. */
    public record AdventureRequest(@NotBlank @Size(max = 160) String title, @Size(max = 2000) String description,
                                   Long regionId, Long trailId, @NotNull @Future Instant startAt,
                                   @Size(max = 20000) String notes,
                                   @Size(max = 200) List<@Valid @NotNull ItemRequest> items) {}

    public record ItemRequest(@NotBlank @Size(max = 60) String category, @NotBlank @Size(max = 120) String name,
                              @Min(1) @Max(999) Integer quantity) {}

    /** {@code version} is the notesVersion the edit was based on. */
    public record NotesRequest(@NotNull @Size(max = 20000) String notes, @NotNull Integer version) {}

    public record RepeatRequest(@NotNull @Future Instant startAt, boolean inviteParticipants) {}

    public record InviteRequest(@NotBlank @Size(max = 31) String username) {}

    public record ParticipantDto(Long id, UserSummary user, ParticipationStatus status) {}

    public record ItemDto(Long id, String category, String name, int quantity, UserSummary claimedBy,
                          UserSummary lockedBy, Instant lockExpiresAt, boolean checked, UserSummary checkedBy) {
        public static ItemDto of(AdventureItem i, Instant now) {
            User holder = i.activeLockHolder(now);
            return new ItemDto(i.getId(), i.getCategory(), i.getName(), i.getQuantity(),
                    UserSummary.of(i.getClaimedBy()), UserSummary.of(holder),
                    holder == null ? null : i.getLockExpiresAt(), i.isChecked(), UserSummary.of(i.getCheckedBy()));
        }
    }

    public record AdventureSummary(Long id, String title, Long regionId, String regionName, Long trailId,
                                   String trailName, UserSummary creator, Instant startAt, AdventureStatus status,
                                   ParticipationStatus myStatus, Long participationId, long participantCount,
                                   long itemCount, long checkedCount) {}

    /** Notes and items stay empty until an invitation is accepted. */
    public record AdventureDetail(AdventureSummary summary, String description, String notes, Integer notesVersion,
                                  Long repeatedFromId, List<ParticipantDto> participants, List<ItemDto> items) {}
}
