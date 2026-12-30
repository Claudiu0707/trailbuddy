package ro.trailbuddy;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import ro.trailbuddy.service.AdventureService;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AdventureTest extends IntegrationTest {
    @Autowired AdventureService adventures;

    record Trip(long id, long item) {}

    Trip trip(Session creator, Session... members) throws Exception {
        long trail = jdbc.queryForObject("select id from trails where osm_id = 2047862", Long.class);
        JsonNode a = body(post("/adventures", creator, """
                {"title":"Peleaga","trailId":%d,"startAt":"%s","notes":"Meet at 7",
                 "items":[{"category":"Safety","name":"First aid kit","quantity":1}]}
                """.formatted(trail, inDays(5))).andExpect(status().isCreated())
                .andExpect(jsonPath("$.summary.regionName").value("Retezat")));
        long id = a.at("/summary/id").asLong();
        for (Session m : members) {
            invite(id, creator, m);
            accept(id, m);
        }
        return new Trip(id, a.at("/items/0/id").asLong());
    }

    void invite(long id, Session by, Session who) throws Exception {
        post("/adventures/" + id + "/invites", by, "{\"username\":\"@%s\"}".formatted(who.username()))
                .andExpect(status().isCreated());
    }

    void accept(long id, Session who) throws Exception {
        long participation = body(get("/adventures/" + id, who)).at("/summary/participationId").asLong();
        post("/adventures/participations/" + participation + "/accept", who).andExpect(status().isNoContent());
    }

    static String inDays(int days) {
        return Instant.now().plus(days, ChronoUnit.DAYS).toString();
    }

    @Test
    void invitationsAndPrivacy() throws Exception {
        Session ana = newUser(), dan = newUser(), eve = newUser();
        Trip t = trip(ana);
        get("/adventures/" + t.id(), dan).andExpect(status().isNotFound());
        invite(t.id(), ana, dan);
        post("/adventures/" + t.id() + "/invites", ana, "{\"username\":\"%s\"}".formatted(dan.username()))
                .andExpect(status().isConflict());
        // Invited but not in yet: sees the plan, not the notes or the backpack, and cannot change anything.
        long participation = body(get("/adventures/" + t.id(), dan).andExpect(status().isOk())
                .andExpect(jsonPath("$.notes").doesNotExist()).andExpect(jsonPath("$.items", hasSize(0))))
                .at("/summary/participationId").asLong();
        post("/adventures/items/" + t.item() + "/claim", dan).andExpect(status().isForbidden());
        post("/adventures/participations/" + participation + "/accept", eve).andExpect(status().isNotFound());
        post("/adventures/participations/" + participation + "/accept", dan).andExpect(status().isNoContent());
        get("/adventures/" + t.id(), dan).andExpect(jsonPath("$.notes").value("Meet at 7"))
                .andExpect(jsonPath("$.summary.participantCount").value(2));
        get("/notifications", ana).andExpect(jsonPath("$.page.items[0].type").value("PARTICIPATION_ACCEPTED"));
        get("/notifications", dan).andExpect(jsonPath("$.page.items[0].type").value("ADVENTURE_INVITE"));
    }

    @Test
    void blockedUsersCannotBeInvited() throws Exception {
        Session ana = newUser(), dan = newUser(), eve = newUser();
        Trip t = trip(ana, dan);
        post("/blocks/" + ana.username(), eve);
        String body = "{\"username\":\"%s\"}".formatted(eve.username());
        post("/adventures/" + t.id() + "/invites", ana, body).andExpect(status().isNotFound());
        // Not through a friend either: the block is with the creator.
        post("/adventures/" + t.id() + "/invites", dan, body).andExpect(status().isNotFound());
    }

    @Test
    void lockStopsOthersUntilReleasedOrExpired() throws Exception {
        Session ana = newUser(), dan = newUser();
        Trip t = trip(ana, dan);
        String item = "/adventures/items/" + t.item();
        String edit = "{\"category\":\"Safety\",\"name\":\"Big first aid kit\",\"quantity\":2}";
        call(HttpMethod.PATCH, item, ana, edit).andExpect(jsonPath("$.code").value("LOCK_REQUIRED"));

        post(item + "/lock", ana).andExpect(jsonPath("$.lockedBy.username").value(ana.username()));
        for (String action : List.of("lock", "unlock", "claim", "check", "heartbeat")) {
            post(item + "/" + action, dan).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ITEM_LOCKED"));
        }
        delete(item, dan).andExpect(status().isConflict());
        post(item + "/heartbeat", ana).andExpect(status().isOk());
        call(HttpMethod.PATCH, item, ana, edit).andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.lockedBy").doesNotExist());

        post(item + "/lock", ana);
        jdbc.update("update adventure_items set lock_expires_at = now() - interval '1 second' where id = ?", t.item());
        post(item + "/heartbeat", ana).andExpect(jsonPath("$.code").value("LOCK_REQUIRED"));
        post(item + "/lock", dan).andExpect(status().isOk());
        post(item + "/unlock", dan).andExpect(status().isOk());
    }

    @Test
    void claimsDecideWhoTicksItemsOff() throws Exception {
        Session ana = newUser(), dan = newUser(), eve = newUser();
        Trip t = trip(ana, dan, eve);
        String item = "/adventures/items/" + t.item();
        post(item + "/check", eve).andExpect(jsonPath("$.checkedBy.username").value(eve.username()));
        post(item + "/uncheck", dan).andExpect(jsonPath("$.checked").value(false));
        post(item + "/claim", dan).andExpect(jsonPath("$.claimedBy.username").value(dan.username()));
        post(item + "/claim", eve).andExpect(jsonPath("$.code").value("ALREADY_CLAIMED"));
        post(item + "/check", eve).andExpect(jsonPath("$.code").value("CLAIMED_BY_OTHER"));
        post(item + "/unclaim", eve).andExpect(status().isConflict());
        post(item + "/check", dan).andExpect(jsonPath("$.checked").value(true));
        get("/adventures", ana).andExpect(jsonPath("$[0].checkedCount").value(1));
        post(item + "/uncheck", ana).andExpect(status().isOk());
        post(item + "/check", newUser()).andExpect(status().isNotFound());
    }

    @Test
    void simultaneousClaimsHaveExactlyOneWinner() throws Exception {
        Session creator = newUser();
        Session[] members = new Session[6];
        for (int i = 0; i < members.length; i++) {
            members[i] = newUser();
        }
        Trip t = trip(creator, members);
        for (String action : List.of("lock", "claim")) {
            CountDownLatch start = new CountDownLatch(1);
            List<Integer> statuses = new ArrayList<>();
            try (ExecutorService pool = Executors.newFixedThreadPool(members.length)) {
                List<Future<Integer>> results = new ArrayList<>();
                for (Session m : members) {
                    results.add(pool.submit(() -> {
                        start.await();
                        return post("/adventures/items/" + t.item() + "/" + action, m).andReturn().getResponse().getStatus();
                    }));
                }
                start.countDown();
                for (Future<Integer> r : results) {
                    statuses.add(r.get(20, TimeUnit.SECONDS));
                }
            }
            assertThat(statuses).filteredOn(s -> s == 200).hasSize(1);
            assertThat(statuses).filteredOn(s -> s == 409).hasSize(members.length - 1);
            jdbc.update("update adventure_items set locked_by = null, lock_expires_at = null where id = ?", t.item());
        }
    }

    @Test
    void notesRejectStaleEdits() throws Exception {
        Session ana = newUser(), dan = newUser();
        Trip t = trip(ana, dan);
        String notes = "/adventures/" + t.id() + "/notes";
        call(HttpMethod.PATCH, notes, ana, "{\"notes\":\"Ana's\",\"version\":0}").andExpect(jsonPath("$.notesVersion").value(1));
        call(HttpMethod.PATCH, notes, dan, "{\"notes\":\"Dan's\",\"version\":0}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOTES_CHANGED"));
        get("/adventures/" + t.id(), dan).andExpect(jsonPath("$.notes").value("Ana's"));
    }

    @Test
    void leavingHandsOverAndReleasesItems() throws Exception {
        Session ana = newUser(), dan = newUser();
        Trip t = trip(ana, dan);
        post("/adventures/items/" + t.item() + "/claim", ana);
        post("/adventures/items/" + t.item() + "/lock", ana);
        post("/adventures/" + t.id() + "/leave", ana).andExpect(status().isNoContent());
        get("/adventures/" + t.id(), ana).andExpect(status().isNotFound());
        get("/adventures/" + t.id(), dan).andExpect(jsonPath("$.summary.creator.username").value(dan.username()))
                .andExpect(jsonPath("$.items[0].claimedBy").doesNotExist())
                .andExpect(jsonPath("$.items[0].lockedBy").doesNotExist());
        post("/adventures/" + t.id() + "/leave", dan).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from adventures where id = ?", Long.class, t.id())).isZero();
    }

    @Test
    void archivedTripsAreFrozenButRepeatable() throws Exception {
        Session ana = newUser(), dan = newUser();
        Trip t = trip(ana, dan);
        post("/adventures/items/" + t.item() + "/claim", ana);
        post("/adventures/items/" + t.item() + "/check", ana);
        jdbc.update("update adventures set start_at = now() - interval '2 days' where id = ?", t.id());
        adventures.archivePast();
        get("/adventures/" + t.id(), ana).andExpect(jsonPath("$.summary.status").value("ARCHIVED"));
        post("/adventures/items/" + t.item() + "/uncheck", ana).andExpect(jsonPath("$.code").value("ADVENTURE_ARCHIVED"));

        post("/adventures/" + t.id() + "/repeat", ana, "{\"startAt\":\"2020-01-01T00:00:00Z\"}").andExpect(status().isBadRequest());
        post("/adventures/" + t.id() + "/repeat", ana, "{\"startAt\":\"%s\",\"inviteParticipants\":true}".formatted(inDays(30)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.repeatedFromId").value(t.id()))
                .andExpect(jsonPath("$.items[0].checked").value(false))
                .andExpect(jsonPath("$.items[0].claimedBy").doesNotExist())
                .andExpect(jsonPath("$.participants[*].status", containsInAnyOrder("ACCEPTED", "PENDING")));
    }

    @Test
    void creationIsValidated() throws Exception {
        post("/adventures", newUser(), "{\"title\":\"x\",\"startAt\":\"%s\"}".formatted(inDays(1)))
                .andExpect(jsonPath("$.code").value("REGION_REQUIRED"));
        post("/adventures", newUser(), "{\"title\":\"x\",\"regionId\":1,\"startAt\":\"2020-01-01T00:00:00Z\"}")
                .andExpect(status().isBadRequest());
    }
}
