package com.protectyou.claims.common.security;

import java.util.List;
import org.springframework.security.core.userdetails.User;

/** The signed-in adjuster, as held in the session. */
public class AdjusterPrincipal extends User {

    private final Long adjusterId;
    private final String displayName;

    public AdjusterPrincipal(Long adjusterId, String displayName, String username, String passwordHash) {
        super(username, passwordHash, List.of());
        this.adjusterId = adjusterId;
        this.displayName = displayName;
    }

    public Long adjusterId() {
        return adjusterId;
    }

    public String displayName() {
        return displayName;
    }
}
