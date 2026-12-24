package com.protectyou.claims.claim;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class Adjuster {

    @Id
    private Long id;
    private String name;

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }
}
