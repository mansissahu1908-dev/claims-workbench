package com.protectyou.claims.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Signs in for real, without the shortcuts the other API tests use. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:security;DB_CLOSE_DELAY=-1",
        "spring.h2.console.enabled=true",   // the console adds its own filter chain
        "app.outbox.delay-ms=3600000"
})
@AutoConfigureMockMvc
class SecurityTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;

    private ResultActions login(String username, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").with(csrf())
                .param("username", username).param("password", password));
    }

    private MockHttpSession signedIn(String username) throws Exception {
        HttpSession session = login(username, "claims-demo").andExpect(status().isNoContent())
                .andReturn().getRequest().getSession(false);
        return (MockHttpSession) session;
    }

    @Test
    void nothingIsReadableWithoutSigningIn() throws Exception {
        for (String url : new String[] {"/api/v1/claims", "/api/v1/claims/1", "/api/v1/documents/1/content",
                "/api/v1/auth/me"}) {
            mvc.perform(get(url))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }
    }

    @Test
    void wrongPasswordAndUnknownUserGetTheSameAnswer() throws Exception {
        for (String user : new String[] {"asha", "nobody"}) {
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

    @Test
    void theSessionDecidesWhoActed() throws Exception {
        MockHttpSession session = signedIn("ben");

        mvc.perform(post("/api/v1/claims/1/status").session(session).with(csrf())
                        .header("X-Adjuster-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"toStatus":"UNDER_REVIEW","expectedVersion":0}"""))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/claims/1/events").session(session))
                .andExpect(jsonPath("$[0].actor").value("Ben Wong"));
    }

    @Test
    void writesWithoutACsrfTokenAreRefused() throws Exception {
        mvc.perform(post("/api/v1/claims/2/status").session(signedIn("asha"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void signingOutEndsTheSession() throws Exception {
        MockHttpSession session = signedIn("citra");

        mvc.perform(post("/api/v1/auth/logout").session(session).with(csrf()))
                .andExpect(status().isNoContent());

        assertThat(session.isInvalid()).isTrue();
    }
}
