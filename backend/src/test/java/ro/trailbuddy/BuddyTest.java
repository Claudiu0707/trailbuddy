package ro.trailbuddy;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class BuddyTest extends IntegrationTest {

    @Test
    void acceptedBuddiesAreSymmetric() throws Exception {
        Session ana = newUser(), dan = newUser(), eve = newUser();
        long id = body(post("/buddies/requests/" + dan.username(), ana).andExpect(status().isCreated()))
                .get("requestId").asLong();
        post("/buddies/requests/" + dan.username(), ana).andExpect(status().isConflict());
        // Only the addressee may accept.
        post("/buddies/requests/" + id + "/accept", ana).andExpect(status().isNotFound());
        post("/buddies/requests/" + id + "/accept", eve).andExpect(status().isNotFound());
        get("/notifications", dan).andExpect(jsonPath("$.page.items[0].type").value("FOLLOW_REQUEST"));
        post("/buddies/requests/" + id + "/accept", dan).andExpect(status().isNoContent());
        get("/buddies", ana).andExpect(jsonPath("$.buddies[0].username").value(dan.username()));
        get("/buddies", dan).andExpect(jsonPath("$.buddies[0].username").value(ana.username()));
        get("/notifications", ana).andExpect(jsonPath("$.page.items[0].type").value("FOLLOW_ACCEPTED"));

        delete("/buddies/" + ana.username(), dan).andExpect(status().isNoContent());
        get("/buddies", ana).andExpect(jsonPath("$.buddies", hasSize(0)));
    }

    @Test
    void crossedRequestsBecomeBuddies() throws Exception {
        Session ana = newUser(), dan = newUser();
        makeBuddies(ana, dan);
        get("/users/" + dan.username(), ana).andExpect(jsonPath("$.relation").value("BUDDIES"));
    }

    @Test
    void requestsCanBeCancelledDeniedAndSentAgain() throws Exception {
        Session ana = newUser(), dan = newUser();
        long id = body(post("/buddies/requests/" + dan.username(), ana)).get("requestId").asLong();
        post("/buddies/requests/" + id + "/cancel", dan).andExpect(status().isNotFound());
        post("/buddies/requests/" + id + "/cancel", ana).andExpect(status().isNoContent());
        id = body(post("/buddies/requests/" + dan.username(), ana)).get("requestId").asLong();
        post("/buddies/requests/" + id + "/deny", dan).andExpect(status().isNoContent());
        post("/buddies/requests/" + ana.username(), dan).andExpect(status().isCreated())
                .andExpect(jsonPath("$.relation").value("REQUEST_SENT"));
    }

    @Test
    void peopleSearchIgnoresDiacritics() throws Exception {
        Session ana = newUser();
        call(HttpMethod.PUT, "/users/me", ana, "{\"displayName\":\"Ștefan Pătru\"}").andExpect(status().isOk());
        get("/users/search?q=stefan patru", newUser())
                .andExpect(jsonPath("$[*].user.username", hasItem(ana.username())));
    }

    @Test
    void blockingEndsTheFriendshipAndHidesBothWays() throws Exception {
        Session ana = newUser(), dan = newUser();
        makeBuddies(ana, dan);
        post("/blocks/" + dan.username(), ana).andExpect(status().isNoContent());
        get("/buddies", dan).andExpect(jsonPath("$.buddies", hasSize(0)));
        post("/buddies/requests/" + ana.username(), dan).andExpect(status().isNotFound());
        post("/buddies/requests/" + dan.username(), ana).andExpect(status().isNotFound());
        get("/users/" + ana.username(), dan).andExpect(status().isNotFound());
        get("/users/search?q=" + ana.username(), dan).andExpect(jsonPath("$", hasSize(0)));
        // Only the blocker can lift the block.
        delete("/blocks/" + ana.username(), dan).andExpect(status().isNoContent());
        post("/buddies/requests/" + ana.username(), dan).andExpect(status().isNotFound());
        delete("/blocks/" + dan.username(), ana).andExpect(status().isNoContent());
        post("/buddies/requests/" + ana.username(), dan).andExpect(status().isCreated());
    }

    @Test
    void notificationsBelongToTheirRecipient() throws Exception {
        Session ana = newUser(), dan = newUser();
        post("/buddies/requests/" + dan.username(), ana);
        long id = body(get("/notifications", dan)).at("/page/items/0/id").asLong();
        post("/notifications/" + id + "/read", ana).andExpect(status().isNotFound());
        get("/notifications", dan).andExpect(jsonPath("$.unread").value(1));
        post("/notifications/" + id + "/read", dan).andExpect(status().isNoContent());
        get("/notifications", dan).andExpect(jsonPath("$.unread").value(0));
    }

    @Test
    void searchTreatsWildcardsLiterally() throws Exception {
        get("/users/search?q=%", newUser()).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }
}
