package com.protectyou.claims.support;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Inserts the rows a test needs and returns their generated ids, so no test relies on seeded ids or
 * names. Plain JDBC, because the application never creates these entities itself. Use it with
 * {@code @Import(TestData.class)}.
 */
public class TestData {

    public record TestAdjuster(long id, String name, String username, String password) {
    }

    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;

    TestData(JdbcTemplate jdbc, PasswordEncoder encoder) {
        this.jdbc = jdbc;
        this.encoder = encoder;
    }

    public TestAdjuster adjuster() {
        String suffix = suffix();
        String name = "Adjuster " + suffix;
        String username = "test-" + suffix;
        String password = UUID.randomUUID().toString();
        long id = insert("INSERT INTO adjuster (name, username, password_hash) VALUES (?, ?, ?)",
                name, username, encoder.encode(password));
        return new TestAdjuster(id, name, username, password);
    }

    /** A motor policy held by a new claimant. */
    public long policy(String market, String claimantName) {
        long holder = insert("INSERT INTO claimant (name) VALUES (?)", claimantName);
        return insert("""
                INSERT INTO policy (policy_number, type, market, holder_id, start_date, end_date)
                VALUES (?, 'MOTOR', ?, ?, CURRENT_DATE - 30, CURRENT_DATE + 335)""",
                "P-" + suffix(), market, holder);
    }

    public long claim(long policyId, long assigneeId, String status, String currency, String reserve) {
        return insert("""
                INSERT INTO claim (claim_number, policy_id, assignee_id, status, priority, loss_date, reported_at,
                    description, currency, reserve_amount, paid_amount, updated_at)
                VALUES (?, ?, ?, ?, 'LOW', CURRENT_DATE, CURRENT_TIMESTAMP, 'Test claim', ?, ?, 0,
                    CURRENT_TIMESTAMP)""",
                "T-" + suffix(), policyId, assigneeId, status, currency, new BigDecimal(reserve));
    }

    /** The mail domain selects how the simulated partner behaves. */
    public long repairer(String market, String mailDomain) {
        String suffix = suffix();
        return insert("INSERT INTO repairer (name, market, email) VALUES (?, ?, ?)",
                "Repairer " + suffix, market, "jobs-" + suffix + "@" + mailDomain);
    }

    private long insert(String sql, Object... values) {
        var key = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var statement = connection.prepareStatement(sql, new String[] {"id"});
            for (int i = 0; i < values.length; i++) {
                statement.setObject(i + 1, values[i]);
            }
            return statement;
        }, key);
        return key.getKey().longValue();
    }

    private static String suffix() {
        return UUID.randomUUID().toString().substring(0, 12);
    }
}
