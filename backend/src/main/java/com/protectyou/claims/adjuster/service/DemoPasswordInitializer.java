package com.protectyou.claims.adjuster.service;

import com.protectyou.claims.adjuster.repository.AdjusterRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Gives seeded adjusters the demo password. Only the hash is stored. */
@Component
class DemoPasswordInitializer implements ApplicationRunner {

    private final AdjusterRepository adjusters;
    private final PasswordEncoder encoder;
    private final String demoPassword;

    DemoPasswordInitializer(AdjusterRepository adjusters, PasswordEncoder encoder,
            @Value("${app.security.demo-password:}") String demoPassword) {
        this.adjusters = adjusters;
        this.encoder = encoder;
        this.demoPassword = demoPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!demoPassword.isBlank()) {
            adjusters.findByPasswordHashIsNull()
                    .forEach(a -> a.setPasswordHash(encoder.encode(demoPassword)));
        }
    }
}
