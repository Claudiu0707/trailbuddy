package ro.trailbuddy;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TrailTest extends IntegrationTest {

    long region(String name) {
        return jdbc.queryForObject("select id from regions where name = ?", Long.class, name);
    }

    long trail(long osmId) {
        return jdbc.queryForObject("select id from trails where osm_id = ?", Long.class, osmId);
    }

    @Test
    void guestsCanFilterSeedTrails() throws Exception {
        JsonNode items = body(get("/trails?region=" + region("Bucegi") + "&difficulty=EASY,MEDIUM&maxLen=10&openOnly=true",
                null).andExpect(status().isOk())).get("items");
        assertThat(items).isNotEmpty().allSatisfy(t -> {
            assertThat(t.get("regionName").asText()).isEqualTo("Bucegi");
            assertThat(t.get("difficulty").asText()).isIn("EASY", "MEDIUM");
            assertThat(t.get("lengthKm").asDouble()).isLessThanOrEqualTo(10);
            assertThat(t.get("status").asText()).isEqualTo("OPEN");
            assertThat(t.get("route").size()).isGreaterThan(1);
        });
        get("/trails?marking=red stripe&elevGain=5000", null)
                .andExpect(jsonPath("$.total").value(org.hamcrest.Matchers.greaterThan(0)))
                .andExpect(jsonPath("$.items[*].marking",
                everyItem(containsString("red stripe"))));
        get("/trails?sort=bogus", null).andExpect(status().isBadRequest());
        get("/trails?difficulty=bogus", null).andExpect(status().isBadRequest());
        get("/trails?size=5000", null).andExpect(status().isBadRequest());
    }

    @Test
    void safetySortPutsTheLowestRiskFirst() throws Exception {
        JsonNode items = body(get("/trails?sort=safety&size=100", null)).get("items");
        assertThat(items.findValues("risk")).extracting(r -> r.get("score").asInt()).isSorted();
    }

    @Test
    void detailAndElevationProfile() throws Exception {
        long id = trail(1420939);
        get("/trails/" + id, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.hazardCount", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.summary.risk.reasons", hasItem("The trail has an active warning")))
                .andExpect(jsonPath("$.waypoints[0].name").value("Bușteni"));
        JsonNode profile = body(get("/trails/" + id + "/elevation", null).andExpect(status().isOk()));
        assertThat(profile.get("source").asText()).isEqualTo("MEASURED");
        assertThat(profile.get("points")).hasSize(60);
        assertThat(profile.get("markers").findValuesAsText("kind")).contains("HAZARD", "WAYPOINT");
        get("/trails/999999", null).andExpect(status().isNotFound());
    }

    @Test
    void onlyAdminsCreateTrailsAndGeometryIsValidated() throws Exception {
        String body = """
                {"regionId":%d,"name":"Test ridge","difficulty":"HARD","route":[[45.40,25.45],[45.41,25.45]],
                 "waypoints":[{"name":"A","lat":45.40,"lng":25.45,"elevationM":1000},
                              {"name":"B","lat":45.41,"lng":25.45,"elevationM":1500}]}
                """.formatted(region("Bucegi"));
        post("/trails", null, body).andExpect(status().isUnauthorized());
        post("/trails", newUser(), body).andExpect(status().isForbidden());
        post("/trails", moderator, body).andExpect(status().isForbidden());
        JsonNode created = body(post("/trails", admin, body).andExpect(status().isCreated()));
        assertThat(created.at("/summary/lengthKm").asDouble()).isBetween(1.10, 1.12);
        long id = created.at("/summary/id").asLong();
        // No measured profile offline, so the known waypoint heights are used.
        get("/trails/" + id + "/elevation", null).andExpect(jsonPath("$.source").value("WAYPOINTS"))
                .andExpect(jsonPath("$.points[1].elevationM").value(1500.0));

        post("/trails", admin, body.replace("[45.41,25.45]]", "[200,25.45]]")).andExpect(status().isBadRequest());
        post("/trails", admin, body.replace("[45.41,25.45]]", "[45.40,25.45]]")).andExpect(status().isBadRequest());

        call(HttpMethod.PATCH, "/trails/" + id, newUser(), "{\"status\":\"CLOSED\"}").andExpect(status().isForbidden());
        call(HttpMethod.PATCH, "/trails/" + id, moderator, "{\"status\":\"CLOSED\"}")
                .andExpect(jsonPath("$.summary.risk.level").value("EXTREME"));
        delete("/trails/" + id, admin).andExpect(status().isNoContent());
        get("/trails/" + id, null).andExpect(status().isNotFound());
    }

    @Test
    void onlyAdminsCreateRegions() throws Exception {
        String body = "{\"name\":\"R%d\",\"boundary\":[[45,25],[45,26],[46,26]]}".formatted(System.nanoTime());
        post("/regions", moderator, body).andExpect(status().isForbidden());
        post("/regions", admin, body).andExpect(status().isCreated()).andExpect(jsonPath("$.boundary", hasSize(4)));
        post("/regions", admin, "{\"name\":\"Bow tie\",\"boundary\":[[45,25],[46,26],[46,25],[45,26]]}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_GEOMETRY"));
    }

    @Test
    void overpassSyncJoinsWaysAndIsRepeatable() throws Exception {
        String request = "{\"regionId\":%d}".formatted(region("Bucegi"));
        jdbc.update("delete from trails where osm_id = 900000001");
        post("/trails/sync/overpass", moderator, request).andExpect(status().isForbidden());
        post("/trails/sync/overpass", admin, request).andExpect(status().isOk())
                .andExpect(jsonPath("$.imported").value(1));
        long id = trail(900000001);
        get("/trails/" + id, null)
                .andExpect(jsonPath("$.route", hasSize(5)))
                .andExpect(jsonPath("$.summary.lengthKm", closeTo(1.5, 0.1)))
                .andExpect(jsonPath("$.summary.marking").value("yellow stripe"));
        get("/trails/" + id + "/elevation", null).andExpect(jsonPath("$.source").value("SIMULATED"));
        call(HttpMethod.PATCH, "/trails/" + id, admin, "{\"name\":\"Renamed\"}");
        post("/trails/sync/overpass", admin, request).andExpect(jsonPath("$.imported").value(0))
                .andExpect(jsonPath("$.updated").value(1));
        get("/trails/" + id, null).andExpect(jsonPath("$.summary.name").value("Renamed"));
        delete("/trails/" + id, admin);
        post("/trails/sync/overpass", admin, request).andExpect(jsonPath("$.updated").value(0));
    }

    @Test
    void reviewsReplaceAndDeletionChecksOwnership() throws Exception {
        long id = trail(5397678);
        Session ana = newUser(), dan = newUser();
        post("/trails/" + id + "/reviews", null, "{\"rating\":5}").andExpect(status().isUnauthorized());
        post("/trails/" + id + "/reviews", ana, "{\"rating\":6}").andExpect(status().isBadRequest());
        long first = body(post("/trails/" + id + "/reviews", ana, "{\"rating\":2}").andExpect(status().isCreated()))
                .get("id").asLong();
        long second = body(post("/trails/" + id + "/reviews", ana, "{\"rating\":4}")).get("id").asLong();
        assertThat(second).isEqualTo(first);
        delete("/trails/" + id + "/reviews/" + first, dan).andExpect(status().isForbidden());
        delete("/trails/" + id + "/reviews/" + first, ana).andExpect(status().isNoContent());

        long comment = body(post("/trails/" + id + "/comments", ana, "{\"body\":\"Nice\"}")).get("id").asLong();
        delete("/trails/" + id + "/comments/" + comment, dan).andExpect(status().isForbidden());
        delete("/trails/" + id + "/comments/" + comment, moderator).andExpect(status().isNoContent());
    }

    @Test
    void photosAreCheckedByContent() throws Exception {
        long id = trail(5397678);
        Session ana = newUser();
        byte[] png = java.util.Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==");
        String url = "/api/v1/trails/" + id + "/media";
        mvc.perform(multipart(url).file(new MockMultipartFile("file", "x.png", "image/png", "<html>".repeat(9).getBytes()))
                .header("Authorization", "Bearer " + ana.token())).andExpect(status().isBadRequest());
        mvc.perform(multipart(url).file(new MockMultipartFile("file", "x.png", "image/png", png)))
                .andExpect(status().isUnauthorized());
        String stored = json.readTree(mvc.perform(multipart(url)
                        .file(new MockMultipartFile("file", "../../evil.html", "text/html", png))
                        .header("Authorization", "Bearer " + ana.token()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("url").asText();
        assertThat(stored).matches("/uploads/[a-f0-9-]{36}\\.png");
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(stored))
                .andExpect(status().isOk()).andExpect(content().contentType("image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void weatherIsFlaggedAsSimulatedOffline() throws Exception {
        long id = region("Retezat");
        get("/weather/regions/" + id, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.simulated").value(true)).andExpect(jsonPath("$.forecast", hasSize(7)));
        post("/weather/regions/" + id + "/refresh", null).andExpect(status().isUnauthorized());
        post("/weather/regions/" + id + "/refresh", newUser()).andExpect(status().isOk());
    }

    @Test
    void trailSearchIgnoresDiacriticsAndEscapesWildcards() throws Exception {
        get("/trails?q=balea", null)
                .andExpect(jsonPath("$.items[*].name", hasItem("Cabana Bâlea Cascadă - Cascada Bâlea")));
        get("/trails?q=BÂLEA", null).andExpect(jsonPath("$.total").value(org.hamcrest.Matchers.greaterThan(0)));
        get("/trails?q=_____", null).andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void placeSearchIgnoresDiacritics() throws Exception {
        Session user = newUser();
        get("/geocode?q=balea", user).andExpect(jsonPath("$[*].name", hasItem("Lacul Bâlea")));
        get("/geocode?q=Sinaia", user).andExpect(jsonPath("$[0].kind").value("PLACE"));
    }
}
