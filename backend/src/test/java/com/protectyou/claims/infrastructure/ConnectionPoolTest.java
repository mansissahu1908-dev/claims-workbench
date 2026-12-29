package com.protectyou.claims.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.protectyou.claims.support.ApiTestSupport;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ConnectionPoolTest extends ApiTestSupport {

    @Autowired
    private DataSource dataSource;

    @Test
    void connectionsArePooledWithExplicitLimits() {
        assertThat(dataSource).isInstanceOfSatisfying(HikariDataSource.class, pool -> {
            assertThat(pool.getMaximumPoolSize()).isEqualTo(10);
            assertThat(pool.getConnectionTimeout()).isEqualTo(3000);
        });
    }
}
