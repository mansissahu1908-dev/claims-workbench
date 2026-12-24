package com.protectyou.claims.adjuster.domain;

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
