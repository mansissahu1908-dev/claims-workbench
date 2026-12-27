package com.protectyou.claims.adjuster.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class Adjuster {

    @Id
    private Long id;
    private String name;
    private String username;
    private String passwordHash;

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }
}
