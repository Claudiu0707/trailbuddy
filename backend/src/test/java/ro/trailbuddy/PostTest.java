package ro.trailbuddy;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PostTest extends IntegrationTest {

    long feedPost(Session who, String visibility) throws Exception {
        return body(post("/posts/feed", who, "{\"body\":\"Hello\",\"visibility\":\"%s\",\"tags\":[\"#Bucegi\",\"bucegi\",\"iarnă\"]}"
                .formatted(visibility)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.tags", contains("bucegi", "iarnă")))).get("id").asLong();
    }

    boolean inFeed(Session viewer, String tab, long id) throws Exception {
        JsonNode items = body(get("/feed?size=50&tab=" + tab, viewer).andExpect(status().isOk())).get("items");
        return items.findValuesAsText("id").contains(String.valueOf(id));
    }

    @Test
    void visibilityMatrix() throws Exception {
        Session author = newUser(), buddy = newUser(), stranger = newUser();
        makeBuddies(author, buddy);
        long pub = feedPost(author, "PUBLIC"), friends = feedPost(author, "FRIENDS"), priv = feedPost(author, "PRIVATE");

        assertThat(inFeed(author, "buddies", priv)).isTrue();
        assertThat(inFeed(buddy, "buddies", pub)).isTrue();
        assertThat(inFeed(buddy, "buddies", friends)).isTrue();
        assertThat(inFeed(buddy, "buddies", priv)).isFalse();
        assertThat(inFeed(stranger, "buddies", pub)).isFalse();
        assertThat(inFeed(stranger, "public", pub)).isTrue();
        assertThat(inFeed(null, "public", pub)).isTrue();
        assertThat(inFeed(buddy, "public", friends)).isFalse();

        get("/posts/" + friends, buddy).andExpect(status().isOk());
        for (Session outsider : new Session[]{stranger, null}) {
            get("/posts/" + friends, outsider).andExpect(status().isNotFound());
            get("/posts/" + friends + "/comments", outsider).andExpect(status().isNotFound());
        }
        // What you cannot see, you cannot interact with.
        post("/posts/" + friends + "/like", stranger).andExpect(status().isNotFound());
        post("/posts/" + priv + "/comments", buddy, "{\"body\":\"hi\"}").andExpect(status().isNotFound());
        get("/feed?tab=buddies", null).andExpect(status().isUnauthorized());
        get("/feed?tab=bogus", author).andExpect(status().isBadRequest());
    }

    @Test
    void blocksHidePublicPostsAndCommentsBothWays() throws Exception {
        Session author = newUser(), blocked = newUser(), third = newUser();
        long pub = feedPost(author, "PUBLIC"), other = feedPost(third, "PUBLIC");
        post("/posts/" + other + "/comments", author, "{\"body\":\"by author\"}").andExpect(status().isCreated());
        post("/blocks/" + blocked.username(), author);
        assertThat(inFeed(blocked, "public", pub)).isFalse();
        get("/posts/" + pub, blocked).andExpect(status().isNotFound());
        get("/posts/" + other + "/comments", blocked).andExpect(jsonPath("$.items", hasSize(0)));
        get("/posts/" + other, blocked).andExpect(jsonPath("$.commentCount").value(0));
        get("/posts/" + other, third).andExpect(jsonPath("$.commentCount").value(1));
    }

    @Test
    void likesAreIdempotent() throws Exception {
        Session author = newUser(), fan = newUser();
        long id = feedPost(author, "PUBLIC");
        post("/posts/" + id + "/like", fan).andExpect(status().isNoContent());
        post("/posts/" + id + "/like", fan).andExpect(status().isNoContent());
        get("/posts/" + id, fan).andExpect(jsonPath("$.likeCount").value(1)).andExpect(jsonPath("$.likedByMe").value(true));
        delete("/posts/" + id + "/like", fan).andExpect(status().isNoContent());
        get("/posts/" + id, null).andExpect(jsonPath("$.likeCount").value(0)).andExpect(jsonPath("$.likedByMe").value(false));
    }

    @Test
    void deletionIsSoftAndOwnerOnly() throws Exception {
        Session author = newUser(), stranger = newUser();
        long id = feedPost(author, "PUBLIC");
        delete("/posts/" + id, stranger).andExpect(status().isForbidden());
        delete("/posts/" + id, moderator).andExpect(status().isForbidden());
        delete("/posts/" + id, author).andExpect(status().isNoContent());
        get("/posts/" + id, author).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("select deleted_at is not null from posts where id = ?", Boolean.class, id)).isTrue();
    }

    @Test
    void commentDeletionRights() throws Exception {
        Session author = newUser(), commenter = newUser(), stranger = newUser();
        long id = feedPost(author, "PUBLIC");
        long first = comment(id, commenter), second = comment(id, commenter), third = comment(id, commenter);
        delete("/comments/" + first, stranger).andExpect(status().isForbidden());
        delete("/comments/" + first, commenter).andExpect(status().isNoContent());
        delete("/comments/" + second, author).andExpect(status().isNoContent());
        delete("/comments/" + third, moderator).andExpect(status().isNoContent());
    }

    @Test
    void blogsListWithoutContent() throws Exception {
        Session author = newUser();
        ResultActions created = post("/posts/blog", author,
                "{\"title\":\"Winter\",\"summary\":\"S\",\"content\":\"# Long text\"}").andExpect(status().isCreated());
        long id = body(created).get("id").asLong();
        get("/feed?tab=blogs", null).andExpect(jsonPath("$.items[0].id").value(id))
                .andExpect(jsonPath("$.items[0].content").doesNotExist());
        get("/posts/" + id, null).andExpect(jsonPath("$.content").value("# Long text"));
        assertThat(inFeed(null, "public", id)).isFalse();
    }

    private long comment(long post, Session who) throws Exception {
        return body(post("/posts/" + post + "/comments", who, "{\"body\":\"hi\"}").andExpect(status().isCreated()))
                .get("id").asLong();
    }
}
