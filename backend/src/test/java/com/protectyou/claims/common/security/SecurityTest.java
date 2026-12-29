package com.protectyou.claims.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.protectyou.claims.support.TestData;
import com.protectyou.claims.support.TestData.TestAdjuster;
import jakarta.servlet.http.HttpSession;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Signs in for real, without the shortcuts the other API tests use. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:security;DB_CLOSE_DELAY=-1",
        "spring.h2.console.enabled=true",   // the console adds its own filter chain
        "app.outbox.delay-ms=3600000"
})
@AutoConfigureMockMvc
@Import(TestData.class)
class SecurityTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private TestData data;
    @Autowired
    private PasswordEncoder encoder;
    @Value("${app.security.demo-password}")
    private String demoPassword;

    private ResultActions login(String username, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").with(csrf())
                .param("username", username).param("password", password));
    }

    private MockHttpSession signedIn(TestAdjuster adjuster) throws Exception {
        HttpSession session = login(adjuster.username(), adjuster.password()).andExpect(status().isNoContent())
                .andReturn().getRequest().getSession(false);
        return (MockHttpSession) session;
    }

    private long newClaim(long assigneeId) {
        return data.claim(data.policy("SG", "Claimant"), assigneeId, "NEW", "SGD", "0");
    }

    @Test
    void nothingIsReadableWithoutSigningIn() throws Exception {
        long claim = newClaim(data.adjuster().id());

        for (String url : new String[] {"/api/v1/claims", "/api/v1/claims/" + claim,
                "/api/v1/documents/" + Long.MAX_VALUE + "/content", "/api/v1/auth/me"}) {
            mvc.perform(get(url))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }
    }

    @Test
    void wrongPasswordAndUnknownUserGetTheSameAnswer() throws Exception {
        for (String user : new String[] {data.adjuster().username(), "nobody-" + UUID.randomUUID()}) {
            login(user, "wrong")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
        }
    }

    @Test
    void passwordsAreStoredHashed() {
        assertThat(jdbc.queryForList("SELECT password_hash FROM adjuster", String.class))
                .allMatch(hash -> hash.startsWith("$2"));
    }

    /** Seeded adjusters are given the demo password on start. */
    @Test
    void seededAdjustersGetTheDemoPassword() {
        assertThat(jdbc.queryForList(
                "SELECT password_hash FROM adjuster WHERE username NOT LIKE 'test-%'", String.class))
                .isNotEmpty()
                .allMatch(hash -> encoder.matches(demoPassword, hash));
    }

    @Test
    void seededAdjustersCanSignInWithTheirFirstName() throws Exception {
        for (String name : jdbc.queryForList(
                "SELECT name FROM adjuster WHERE username NOT LIKE 'test-%'", String.class)) {
            login(name.substring(0, name.indexOf(' ')).toLowerCase(), demoPassword)
                    .andExpect(status().isNoContent());
        }
    }

    @Test
    void signingInReplacesTheSessionId() throws Exception {
        TestAdjuster adjuster = data.adjuster();
        MockHttpSession session = new MockHttpSession();
        String before = session.getId();

        mvc.perform(post("/api/v1/auth/login").session(session).with(csrf())
                        .param("username", adjuster.username()).param("password", adjuster.password()))
                .andExpect(status().isNoContent());

        assertThat(session.getId()).isNotEqualTo(before);
    }

    @Test
    void theSessionDecidesWhoActed() throws Exception {
        TestAdjuster actor = data.adjuster();
        TestAdjuster other = data.adjuster();   // someone else, whom the spoofed header names
        long claim = newClaim(actor.id());
        MockHttpSession session = signedIn(actor);

        mvc.perform(post("/api/v1/claims/{id}/status", claim).session(session).with(csrf())
                        .header("X-Adjuster-Id", other.id())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"toStatus":"UNDER_REVIEW","expectedVersion":0}"""))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/claims/{id}/events", claim).session(session))
                .andExpect(jsonPath("$[0].actor").value(actor.name()));
    }

    @Test
    void writesWithoutACsrfTokenAreRefused() throws Exception {
        TestAdjuster adjuster = data.adjuster();

        mvc.perform(post("/api/v1/claims/{id}/status", newClaim(adjuster.id())).session(signedIn(adjuster))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void signingOutEndsTheSession() throws Exception {
        MockHttpSession session = signedIn(data.adjuster());

        mvc.perform(post("/api/v1/auth/logout").session(session).with(csrf()))
                .andExpect(status().isNoContent());

        assertThat(session.isInvalid()).isTrue();
    }
}
