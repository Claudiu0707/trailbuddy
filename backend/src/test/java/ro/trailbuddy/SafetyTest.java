package ro.trailbuddy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ro.trailbuddy.service.SafetyService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class SafetyTest extends IntegrationTest {
    @Autowired SafetyService safety;

    /** Remote spot (Danube Delta), away from seeded reports; the offset keeps tests apart. */
    long hazardAt(Session who, double lat, String type) throws Exception {
        return body(post("/safety/hazards", who, "{\"type\":\"%s\",\"lat\":%s,\"lng\":29.5,\"description\":\"x\"}"
                .formatted(type, lat)).andExpect(status().isCreated())).get("id").asLong();
    }

    @Test
    void radiusSearchUsesRealDistances() throws Exception {
        Session ana = newUser();
        long id = hazardAt(ana, 44.60, "LANDSLIDE");
        // 0.09 degrees of latitude is 10.0 km.
        get("/safety/hazards?lat=44.69&lng=29.5&radiusKm=10.2", null)
                .andExpect(jsonPath("$[*].id", hasItem((int) id)));
        get("/safety/hazards?lat=44.69&lng=29.5&radiusKm=9.8", null)
                .andExpect(jsonPath("$[*].id", not(hasItem((int) id))));
        // 0.09 degrees of longitude is only 7.1 km here: a planar degree radius would get this wrong.
        get("/safety/hazards?lat=44.60&lng=29.59&radiusKm=7.4", null)
                .andExpect(jsonPath("$[*].id", hasItem((int) id)));
        get("/safety/hazards?lat=44.60&lng=29.59&radiusKm=6.9", null)
                .andExpect(jsonPath("$[*].id", not(hasItem((int) id))));
        get("/safety/hazards?lat=44.60", null).andExpect(status().isBadRequest());
        get("/safety/hazards?lat=95&lng=29&radiusKm=5", null).andExpect(status().isBadRequest());
    }

    @Test
    void reportsNearATrailAreLinkedToIt() throws Exception {
        var p = jdbc.queryForMap("""
                select id, ST_Y(ST_LineInterpolatePoint(route_line, 0.5)) lat, ST_X(ST_LineInterpolatePoint(route_line, 0.5)) lng
                from trails where osm_id = 2047799""");
        long id = body(post("/safety/hazards", newUser(), "{\"type\":\"FALLEN_TREE\",\"lat\":%s,\"lng\":%s}"
                .formatted(p.get("lat"), p.get("lng"))).andExpect(jsonPath("$.trailId", notNullValue()))).get("id").asLong();
        get("/safety/hazards?trailId=" + p.get("id"), null).andExpect(jsonPath("$[*].id", hasItem((int) id)));
        delete("/safety/hazards/" + id, moderator).andExpect(status().isNoContent());
    }

    @Test
    void votingRules() throws Exception {
        Session ana = newUser(), dan = newUser();
        long id = hazardAt(ana, 44.80, "FALLEN_TREE");
        String url = "/safety/hazards/" + id;
        post(url + "/confirm", null).andExpect(status().isUnauthorized());
        post(url + "/confirm", ana).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OWN_REPORT"));
        post(url + "/confirm", dan).andExpect(jsonPath("$.confirmationsCount").value(1));
        post(url + "/confirm", dan).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ALREADY_VOTED"));
        post(url + "/bump", dan).andExpect(jsonPath("$.bumpCount").value(1));
        // A later visit refreshes the report without counting the same person twice.
        jdbc.update("update hazard_votes set created_at = now() - interval '13 hours' where hazard_id = ?", id);
        post(url + "/confirm", dan).andExpect(status().isOk()).andExpect(jsonPath("$.confirmationsCount").value(1));

        post(url + "/resolve", dan).andExpect(status().isForbidden());
        delete(url, dan).andExpect(status().isForbidden());
        post(url + "/resolve", ana).andExpect(jsonPath("$.resolved").value(true));
        post(url + "/bump", newUser()).andExpect(status().isConflict());
    }

    @Test
    void threePeopleNotSeeingAHazardResolveIt() throws Exception {
        long id = hazardAt(newUser(), 44.85, "FALLEN_TREE");
        for (int i = 1; i <= 3; i++) {
            post("/safety/hazards/" + id + "/not-seen", newUser()).andExpect(jsonPath("$.resolved").value(i == 3));
        }
    }

    @Test
    void freshnessHalvesPerHalfLifeAndStaleReportsAreArchived() throws Exception {
        Session ana = newUser();
        long recent = hazardAt(ana, 44.90, "AVALANCHE_RISK");
        long old = hazardAt(ana, 44.91, "AVALANCHE_RISK");
        long lasting = hazardAt(ana, 44.92, "DAMAGED_BRIDGE");
        jdbc.update("update trail_hazard_reports set last_confirmed_at = now() - interval '2 days' where id = ?", recent);
        jdbc.update("update trail_hazard_reports set last_confirmed_at = now() - interval '12 days' where id in (?, ?)",
                old, lasting);
        safety.decayAndArchive();
        assertThat(freshness(recent)).isBetween(0.49, 0.51);
        assertThat(freshness(lasting)).isGreaterThan(0.7);
        get("/safety/hazards?lat=44.91&lng=29.5&radiusKm=5", null)
                .andExpect(jsonPath("$[*].id", allOf(hasItem((int) recent), hasItem((int) lasting), not(hasItem((int) old)))));
    }

    @Test
    void wildlifeReportsConfirmOncePerPerson() throws Exception {
        Session ana = newUser(), dan = newUser();
        long id = body(post("/safety/wildlife", ana,
                "{\"animal\":\"BEAR\",\"activity\":\"TRACKS\",\"lat\":44.95,\"lng\":29.5}")
                .andExpect(status().isCreated())).get("id").asLong();
        post("/safety/wildlife/" + id + "/confirm", dan).andExpect(jsonPath("$.confirmationsCount").value(1));
        post("/safety/wildlife/" + id + "/confirm", dan).andExpect(status().isConflict());
        get("/safety/wildlife?lat=44.95&lng=29.5&radiusKm=1", null).andExpect(jsonPath("$[*].id", hasItem((int) id)));
        delete("/safety/wildlife/" + id, dan).andExpect(status().isForbidden());
    }

    @Test
    void rejectsIncompleteReports() throws Exception {
        post("/safety/hazards", newUser(), "{\"type\":\"LANDSLIDE\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.lat").exists());
        post("/safety/hazards", newUser(), "{\"type\":\"UFO\",\"lat\":45,\"lng\":25}").andExpect(status().isBadRequest());
    }

    double freshness(long id) {
        return jdbc.queryForObject("select freshness from trail_hazard_reports where id = ?", Double.class, id);
    }

    @Test
    void guidesArePublic() throws Exception {
        get("/guides", null).andExpect(status().isOk()).andExpect(jsonPath("$[0].slug").value("call-for-help"))
                .andExpect(jsonPath("$[0].steps", not(empty())));
    }
}
