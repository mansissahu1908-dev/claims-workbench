package com.protectyou.claims.messaging.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class Repairer {

    @Id
    private Long id;
    private String name;
    private String market;
    private String email;

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getMarket() {
        return market;
    }

    public String getEmail() {
        return email;
    }
}
