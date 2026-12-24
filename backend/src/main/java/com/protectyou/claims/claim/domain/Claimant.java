package com.protectyou.claims.claim.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class Claimant {

    @Id
    private Long id;
    private String name;
    private String email;
    private String phone;

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }
}
