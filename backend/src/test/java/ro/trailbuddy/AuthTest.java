package ro.trailbuddy;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthTest extends IntegrationTest {

    @Test
    void registersNormalisesAndNeverLeaksPasswordHash() throws Exception {
        String name = "Mixed" + System.nanoTime();
        post("/auth/register", null, """
                {"username":"%s","email":"%s@Example.com","password":"password123","displayName":"Mixed Case"}
                """.formatted(name, name))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.username").value(name.toLowerCase()))
                .andExpect(jsonPath("$.user.role").value("REGULAR"))
                .andExpect(content().string(not(containsStringIgnoringCase("passwordHash"))))
                .andExpect(content().string(not(containsString("$2a$"))));
        post("/auth/register", null, """
                {"username":"%s","email":"other%s@example.com","password":"password123","displayName":"x"}
                """.formatted(name.toUpperCase(), name))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("USERNAME_TAKEN"));
    }

    @Test
    void rejectsInvalidRegistration() throws Exception {
        post("/auth/register", null, """
                {"username":"a b","email":"nope","password":"short","displayName":""}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", allOf(hasKey("username"), hasKey("email"), hasKey("password"),
                        hasKey("displayName"))));
    }

    @Test
    void cannotRegisterWithAnElevatedRole() throws Exception {
        String name = "x" + System.nanoTime();
        post("/auth/register", null, """
                {"username":"%s","email":"%s@example.com","password":"password123","displayName":"x","role":"ADMINISTRATOR"}
                """.formatted(name, name))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.user.role").value("REGULAR"));
    }

    @Test
    void badCredentialsAndMissingTokenAreUnauthorized() throws Exception {
        post("/auth/login", null, "{\"usernameOrEmail\":\"admin\",\"password\":\"wrong-password\"}")
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
        get("/users/me", null).andExpect(status().isUnauthorized());
        get("/users/me", new Session(1, "x", "not.a.jwt")).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesTheToken() throws Exception {
        Session user = newUser();
        get("/users/me", user).andExpect(status().isOk());
        post("/auth/logout", user).andExpect(status().isNoContent());
        get("/users/me", user).andExpect(status().isUnauthorized());
    }

    @Test
    void staffAreasAreClosedToRegularUsers() throws Exception {
        Session user = newUser();
        get("/admin/health", null).andExpect(status().isUnauthorized());
        get("/admin/health", user).andExpect(status().isForbidden());
        get("/admin/health", moderator).andExpect(status().isForbidden());
        get("/moderation/actions", user).andExpect(status().isForbidden());
    }

    @Test
    void profileUpdateOnlyAcceptsUploadedAvatars() throws Exception {
        Session user = newUser();
        call(HttpMethod.PUT, "/users/me", user, """
                {"displayName":"Ana","bio":"Hello","avatarUrl":"https://evil.example/pixel.png"}
                """).andExpect(status().isBadRequest());
        call(HttpMethod.PUT, "/users/me", user, "{\"displayName\":\"Ana\",\"bio\":\"Hello\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.bio").value("Hello"));
    }

    @Test
    void restrictedAccountsAreReadOnlyAndExpiryIsImmediate() throws Exception {
        Session user = newUser();
        Session other = newUser();
        jdbc.update("update users set account_status='RESTRICTED', restriction_until=now()+interval '1 day' where id=?",
                user.id());
        get("/buddies", user).andExpect(status().isOk());
        post("/buddies/requests/" + other.username(), user)
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCOUNT_RESTRICTED"));
        jdbc.update("update users set restriction_until=now()-interval '1 second' where id=?", user.id());
        post("/buddies/requests/" + other.username(), user).andExpect(status().isCreated());
    }

    @Test
    void bannedAccountsOnlyReachProfileAndAppeals() throws Exception {
        Session user = newUser();
        jdbc.update("update users set account_status='BANNED', ban_reason='spam' where id=?", user.id());
        get("/users/me", user).andExpect(status().isOk()).andExpect(jsonPath("$.banReason").value("spam"));
        get("/notifications", user).andExpect(status().isOk());
        get("/buddies", user).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCOUNT_BANNED"));
    }
}
