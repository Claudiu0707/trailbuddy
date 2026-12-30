package ro.trailbuddy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import ro.trailbuddy.scheduler.MaintenanceJobs;
import ro.trailbuddy.service.SanctionService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ModerationTest extends IntegrationTest {
    @Autowired SanctionService sanctions;
    @Autowired MaintenanceJobs jobs;

    static final String THREE_DAYS = "{\"reason\":\"Spam\",\"days\":3}";
    static final String REASON = "{\"reason\":\"Spam\"}";

    long actionId(Session user) throws Exception {
        return body(get("/appeals", user).andExpect(status().isOk())).at("/0/id").asLong();
    }

    long appeal(Session user, long action) throws Exception {
        return body(post("/appeals", user, "{\"actionId\":%d,\"message\":\"Not fair\"}".formatted(action))
                .andExpect(status().isCreated())).at("/appeal/id").asLong();
    }

    @Test
    void hierarchyIsEnforced() throws Exception {
        Session user = newUser();
        String restrict = "/moderation/users/%d/restrict";
        post(restrict.formatted(admin.id()), user, THREE_DAYS).andExpect(status().isForbidden());
        post(restrict.formatted(admin.id()), moderator, THREE_DAYS).andExpect(status().isForbidden());
        post(restrict.formatted(moderator.id()), moderator, THREE_DAYS).andExpect(status().isForbidden());
        post(restrict.formatted(admin.id()), admin, THREE_DAYS).andExpect(status().isForbidden());
        post(restrict.formatted(user.id()), moderator, THREE_DAYS).andExpect(status().isNoContent());
        post(restrict.formatted(user.id()), moderator, "{\"reason\":\"\",\"days\":3}").andExpect(status().isBadRequest());
    }

    @Test
    void durationsAreCappedByConfiguration() throws Exception {
        Session user = newUser();
        get("/admin/config", moderator).andExpect(status().isForbidden());
        call(HttpMethod.PUT, "/admin/config", admin, "{\"maxRestrictionDays\":10,\"maxBanDays\":20}").andExpect(status().isOk());
        try {
            post("/moderation/users/" + user.id() + "/restrict", moderator, "{\"reason\":\"x\",\"days\":11}")
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("DURATION_TOO_LONG"));
            post("/moderation/users/" + user.id() + "/temp-ban", moderator, "{\"reason\":\"x\",\"days\":20}")
                    .andExpect(status().isNoContent());
        } finally {
            call(HttpMethod.PUT, "/admin/config", admin, "{\"maxRestrictionDays\":30,\"maxBanDays\":90}");
        }
    }

    @Test
    void bannedUserAppealsAndIsReinstated() throws Exception {
        Session user = newUser();
        post("/moderation/users/" + user.id() + "/perm-ban", moderator, REASON).andExpect(status().isNoContent());
        get("/buddies", user).andExpect(jsonPath("$.code").value("ACCOUNT_BANNED"));
        login(user.username(), "password123");
        long action = actionId(user);
        get("/appeals", user).andExpect(jsonPath("$[0].moderator").doesNotExist());
        post("/appeals", newUser(), "{\"actionId\":%d,\"message\":\"x\"}".formatted(action)).andExpect(status().isNotFound());
        long appeal = appeal(user, action);
        post("/appeals", user, "{\"actionId\":%d,\"message\":\"again\"}".formatted(action)).andExpect(status().isConflict());

        String resolve = "/admin/appeals/" + appeal + "/resolve";
        post(resolve, moderator, "{\"overturn\":true}").andExpect(status().isForbidden());
        post(resolve, admin, "{\"overturn\":true,\"note\":\"Sorry\"}").andExpect(jsonPath("$.appeal.status").value("OVERTURNED"));
        post(resolve, admin, "{\"overturn\":false}").andExpect(status().isConflict());
        get("/buddies", user).andExpect(status().isOk());
        get("/notifications", user).andExpect(jsonPath("$.page.items[0].message", containsString("Sorry")));
    }

    @Test
    void overturningOneSanctionUncoversTheOther() throws Exception {
        Session user = newUser();
        post("/moderation/users/" + user.id() + "/restrict", moderator, THREE_DAYS);
        post("/moderation/users/" + user.id() + "/perm-ban", moderator, REASON);
        get("/users/me", user).andExpect(jsonPath("$.accountStatus").value("BANNED"));
        long appeal = appeal(user, actionId(user));
        post("/admin/appeals/" + appeal + "/resolve", admin, "{\"overturn\":true}").andExpect(status().isOk());
        get("/users/me", user).andExpect(jsonPath("$.accountStatus").value("RESTRICTED"));
    }

    @Test
    void expiredSanctionsAreLiftedByTheJob() throws Exception {
        Session user = newUser();
        post("/moderation/users/" + user.id() + "/temp-ban", moderator, THREE_DAYS);
        sanctions.liftExpired();
        assertThat(statusOf(user)).isEqualTo("TEMP_BANNED");
        jdbc.update("update users set ban_until = now() - interval '1 minute' where id = ?", user.id());
        jdbc.update("update moderation_actions set expires_at = now() - interval '1 minute' where target_user_id = ?", user.id());
        sanctions.liftExpired();
        assertThat(statusOf(user)).isEqualTo("ACTIVE");
    }

    @Test
    void removedPostsCanBeRestoredAndSurviveThePurgeWhileAppealed() throws Exception {
        Session user = newUser();
        long appealed = body(post("/posts/feed", user, "{\"body\":\"A\"}")).get("id").asLong();
        long forgotten = body(post("/posts/feed", user, "{\"body\":\"B\"}")).get("id").asLong();
        post("/moderation/posts/" + forgotten + "/remove", user, REASON).andExpect(status().isForbidden());
        post("/moderation/posts/" + forgotten + "/remove", moderator, REASON).andExpect(status().isNoContent());
        post("/moderation/posts/" + appealed + "/remove", moderator, REASON).andExpect(status().isNoContent());
        get("/posts/" + appealed, null).andExpect(status().isNotFound());
        long appeal = appeal(user, actionId(user));
        jdbc.update("update posts set deleted_at = now() - interval '31 days' where id in (?, ?)", appealed, forgotten);
        jobs.purge();
        assertThat(jobs.lastRuns()).filteredOn(r -> r.name().startsWith("Purge")).allMatch(r -> r.ok());
        assertThat(jdbc.queryForList("select id from posts where author_id = ?", Long.class, user.id())).containsExactly(appealed);
        post("/admin/appeals/" + appeal + "/resolve", admin, "{\"overturn\":true}").andExpect(status().isOk());
        get("/posts/" + appealed, null).andExpect(status().isOk());
    }

    @Test
    void rolesAreManagedByAdminsAndApplyImmediately() throws Exception {
        Session user = newUser();
        String url = "/admin/users/" + user.id() + "/role";
        call(HttpMethod.PATCH, url, moderator, "{\"role\":\"MODERATOR\"}").andExpect(status().isForbidden());
        call(HttpMethod.PATCH, "/admin/users/" + admin.id() + "/role", admin, "{\"role\":\"REGULAR\"}").andExpect(status().isConflict());
        call(HttpMethod.PATCH, url, admin, "{\"role\":\"MODERATOR\"}").andExpect(status().isNoContent());
        get("/moderation/actions", user).andExpect(status().isOk());
        call(HttpMethod.PATCH, url, admin, "{\"role\":\"REGULAR\"}").andExpect(status().isNoContent());
        get("/moderation/actions", user).andExpect(status().isForbidden());
    }

    @Test
    void healthReportsDatabaseAndIntegrations() throws Exception {
        get("/admin/health", admin).andExpect(jsonPath("$.databaseUp").value(true))
                .andExpect(jsonPath("$.postgisVersion", startsWith("3.")))
                .andExpect(jsonPath("$.integrations.Weather").value("MOCK"));
    }

    private String statusOf(Session user) {
        return jdbc.queryForObject("select account_status from users where id = ?", String.class, user.id());
    }
}
