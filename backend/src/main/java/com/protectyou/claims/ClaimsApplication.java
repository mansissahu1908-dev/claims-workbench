package com.protectyou.claims;

import java.time.Clock;
import java.time.Duration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ClaimsApplication {

    public static void main(String[] args) {
        SpringApplication.run(ClaimsApplication.class, args);
    }

    @Bean
    Clock clock() {
        // Match the database's microsecond precision; finer values round on save and can
        // land just after "now", hiding a row from the next outbox poll.
        return Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));
    }
}
