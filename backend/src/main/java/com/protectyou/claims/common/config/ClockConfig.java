package com.protectyou.claims.common.config;

import java.time.Clock;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    @Bean
    Clock clock() {
        // Match the database's microsecond precision; finer values round on save and can
        // land just after "now", hiding a row from the next outbox poll.
        return Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));
    }
}
