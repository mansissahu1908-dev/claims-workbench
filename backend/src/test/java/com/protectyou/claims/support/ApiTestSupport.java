package com.protectyou.claims.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcBuilderCustomizer;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Boots the whole API on in-memory H2. Each test creates its own claim, so order does not matter. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:test;DB_CLOSE_DELAY=-1",
        "app.documents-dir=target/test-documents",
        "app.outbox.delay-ms=3600000",
        "app.outbox.retry-delay-ms=0"
})
@AutoConfigureMockMvc
@WithUserDetails("asha")
@Import(ApiTestSupport.CsrfByDefault.class)
public abstract class ApiTestSupport {

    @TestConfiguration
    static class CsrfByDefault {

        @Bean
        MockMvcBuilderCustomizer csrfOnEveryRequest() {
            return builder -> builder.defaultRequest(get("/").with(csrf()));
        }
    }

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected ObjectMapper json;
    @Autowired
    protected JdbcTemplate jdbc;

    /** Inserts a claim on the Singapore motor policy and returns its id. */
    protected long newClaim(String status, String reserve) {
        String number = "T-" + UUID.randomUUID().toString().substring(0, 12);
        jdbc.update("""
                INSERT INTO claim (claim_number, policy_id, assignee_id, status, priority, loss_date, reported_at,
                    description, currency, reserve_amount, paid_amount, updated_at)
                VALUES (?, 1, 1, ?, 'LOW', CURRENT_DATE, CURRENT_TIMESTAMP, 'Test claim', 'SGD', ?, 0,
                    CURRENT_TIMESTAMP)
                """, number, status, new java.math.BigDecimal(reserve));
        return jdbc.queryForObject("SELECT id FROM claim WHERE claim_number = ?", Long.class, number);
    }

    protected JsonNode fetch(String url) throws Exception {
        return json.readTree(mvc.perform(get(url)).andReturn().getResponse().getContentAsString());
    }
}
