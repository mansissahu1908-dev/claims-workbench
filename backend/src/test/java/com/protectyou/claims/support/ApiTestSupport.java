package com.protectyou.claims.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.protectyou.claims.common.security.AdjusterPrincipal;
import com.protectyou.claims.support.TestData.TestAdjuster;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcBuilderCustomizer;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Boots the whole API on in-memory H2. Requests are signed in as one adjuster created for the
 * context; each test creates its own claims, so order does not matter. Real login is covered by
 * SecurityTest.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:test;DB_CLOSE_DELAY=-1",
        "app.documents-dir=target/test-documents",
        "app.outbox.delay-ms=3600000",
        "app.outbox.retry-delay-ms=0"
})
@AutoConfigureMockMvc
@Import({TestData.class, ApiTestSupport.SignedInByDefault.class})
public abstract class ApiTestSupport {

    @TestConfiguration
    static class SignedInByDefault {

        @Bean
        TestAdjuster signedInAdjuster(TestData data) {
            return data.adjuster();
        }

        /** Every request carries the application's own principal and a CSRF token. */
        @Bean
        MockMvcBuilderCustomizer signedInRequests(TestAdjuster adjuster) {
            return builder -> builder.defaultRequest(get("/").with(as(adjuster)).with(csrf()));
        }
    }

    /** Signs a request in as this adjuster, with the application's own principal. */
    protected static RequestPostProcessor as(TestAdjuster adjuster) {
        return user(new AdjusterPrincipal(adjuster.id(), adjuster.name(), adjuster.username(), ""));
    }

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected ObjectMapper json;
    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    protected TestData data;
    @Autowired
    protected TestAdjuster adjuster;

    private Long singaporePolicy;

    /** A Singapore claim assigned to the signed-in adjuster. */
    protected long newClaim(String status, String reserve) {
        if (singaporePolicy == null) {
            singaporePolicy = data.policy("SG", "Claimant " + UUID.randomUUID());
        }
        return data.claim(singaporePolicy, adjuster.id(), status, "SGD", reserve);
    }

    protected JsonNode fetch(String url) throws Exception {
        return json.readTree(mvc.perform(get(url)).andReturn().getResponse().getContentAsString());
    }
}
