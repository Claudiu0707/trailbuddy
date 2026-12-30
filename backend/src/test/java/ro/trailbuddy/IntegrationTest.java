package ro.trailbuddy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Full-stack tests over HTTP against a real PostGIS: the server named by TEST_DB_URL if set, otherwise a container.
 * Tests create their own users, so classes can share one database and one Spring context.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTest {
    protected static final String SEED_PASSWORD = "TrailBuddy1!";

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected JdbcTemplate jdbc;

    private static PostgreSQLContainer<?> container;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        String url = System.getenv("TEST_DB_URL");
        if (url != null) {
            registry.add("spring.datasource.url", () -> url);
            return;
        }
        if (container == null) {
            container = new PostgreSQLContainer<>(
                    DockerImageName.parse("postgis/postgis:16-3.4").asCompatibleSubstituteFor("postgres"));
            container.start();
        }
        registry.add("spring.datasource.url", container::getJdbcUrl);
        registry.add("spring.datasource.username", container::getUsername);
        registry.add("spring.datasource.password", container::getPassword);
    }

    /** A signed-in user. */
    public record Session(long id, String username, String token) {}

    protected Session admin;
    protected Session moderator;

    @BeforeEach
    void signInStaff() throws Exception {
        admin = login("admin", SEED_PASSWORD);
        moderator = login("mod_ioana", SEED_PASSWORD);
    }

    protected Session newUser() throws Exception {
        String name = "t" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        JsonNode body = body(call(HttpMethod.POST, "/auth/register", null, """
                {"username":"%s","email":"%s@example.com","password":"password123","displayName":"%s"}
                """.formatted(name, name, name)));
        return new Session(body.at("/user/id").asLong(), name, body.get("token").asText());
    }

    protected Session login(String username, String password) throws Exception {
        JsonNode body = body(call(HttpMethod.POST, "/auth/login", null,
                "{\"usernameOrEmail\":\"%s\",\"password\":\"%s\"}".formatted(username, password)));
        return new Session(body.at("/user/id").asLong(), username, body.get("token").asText());
    }

    protected void makeBuddies(Session a, Session b) throws Exception {
        post("/buddies/requests/" + b.username(), a);
        post("/buddies/requests/" + a.username(), b);
    }

    protected ResultActions get(String path, Session as) throws Exception {
        return call(HttpMethod.GET, path, as, null);
    }

    protected ResultActions post(String path, Session as) throws Exception {
        return call(HttpMethod.POST, path, as, null);
    }

    protected ResultActions post(String path, Session as, String body) throws Exception {
        return call(HttpMethod.POST, path, as, body);
    }

    protected ResultActions delete(String path, Session as) throws Exception {
        return call(HttpMethod.DELETE, path, as, null);
    }

    protected ResultActions call(HttpMethod method, String path, Session as, String body) throws Exception {
        MockHttpServletRequestBuilder request = request(method, "/api/v1" + path).servletPath("/api/v1" + path.split("\\?")[0]);
        if (as != null) {
            request.header("Authorization", "Bearer " + as.token());
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(request);
    }

    protected JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsByteArray());
    }
}
